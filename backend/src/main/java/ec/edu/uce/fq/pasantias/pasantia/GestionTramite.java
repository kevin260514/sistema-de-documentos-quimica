package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones de Secretaría y del Subdecanato sobre un trámite enviado: bloquearlo con la versión que vieron y
 * cambiar su estado. Solo encuentran los trámites enviados alguna vez ({@link TramitesEnviados}).
 */
@Component
public class GestionTramite {

    private final JdbcClient jdbc;
    private final ApplicationEventPublisher eventos;

    public GestionTramite(JdbcClient jdbc, ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.eventos = eventos;
    }

    /**
     * Bloquea la fila hasta el fin de la transacción. Rechaza con {@code motivo} si el estado no es uno de los
     * {@code admitidos}, y con {@link Motivo#VERSION_DESACTUALIZADA} si otro usuario lo cambió antes.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public EstadoPasantia bloquear(UUID tramite, long versionEsperada, Set<EstadoPasantia> admitidos, Motivo motivo) {
        EstadoYVersion actual = jdbc.sql(
                "SELECT p.estado, p.version FROM pasantia p WHERE p.id = :tramite AND " + TramitesEnviados.CONDICION
                    + " FOR UPDATE")
            .param("tramite", tramite)
            .query((rs, fila) ->
                new EstadoYVersion(EstadoPasantia.valueOf(rs.getString("estado")), rs.getLong("version")))
            .optional()
            .orElseThrow(TramiteNoEncontradoException::new);
        if (!admitidos.contains(actual.estado())) {
            throw new EdicionRechazadaException(motivo);
        }
        if (actual.version() != versionEsperada) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }
        return actual.estado();
    }

    /**
     * Aplica una transición ya validada y publica {@link TransicionTramite}; el trámite debe estar bloqueado por
     * {@link #bloquear}. Para observar se usa {@link #observar}, que además abre el plazo.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void pasarA(UUID tramite, EstadoPasantia origen, EstadoPasantia destino, RolOperativo actor) {
        if (destino.esperaCorreccion()) {
            throw new IllegalArgumentException("Observar un trámite abre su plazo: usa observar().");
        }
        actualizar(tramite, destino, null);
        eventos.publishEvent(new TransicionTramite(tramite, origen, destino, actor));
    }

    /**
     * Observa una etapa (T03, T09) y abre el plazo para corregirla en la misma sentencia: la base exige plazo en todo
     * trámite observado (SPEC-020).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void observar(UUID tramite, EstadoPasantia origen, EstadoPasantia destino, RolOperativo actor,
                         int diasParaCorregir) {
        if (!destino.esperaCorreccion()) {
            throw new IllegalArgumentException(destino + " no es un estado observado.");
        }
        actualizar(tramite, destino, diasParaCorregir);
        eventos.publishEvent(new TransicionTramite(tramite, origen, destino, actor));
    }

    /** Con {@code diasParaCorregir} abre un plazo nuevo; sin él, el plazo queda como estaba. */
    private void actualizar(UUID tramite, EstadoPasantia destino, Integer diasParaCorregir) {
        jdbc.sql("""
                UPDATE pasantia
                SET estado = :destino, version = version + 1, actualizado_en = now(),
                    plazo_correccion = CASE WHEN CAST(:dias AS INTEGER) IS NULL THEN plazo_correccion
                                            ELSE now() + make_interval(days => CAST(:dias AS INTEGER)) END,
                    plazo_avisado_en = CASE WHEN CAST(:dias AS INTEGER) IS NULL THEN plazo_avisado_en END
                WHERE id = :tramite
                """)
            .param("destino", destino.name())
            .param("dias", diasParaCorregir)
            .param("tramite", tramite)
            .update();
    }

    private record EstadoYVersion(EstadoPasantia estado, long version) {}
}
