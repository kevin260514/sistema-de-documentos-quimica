package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones de Secretaría y del Subdecanato sobre un trámite enviado: bloquearlo con la versión que vieron y
 * cambiar su estado. Los borradores son privados del estudiante y no se encuentran.
 */
@Component
public class GestionTramite {

    private final JdbcClient jdbc;

    public GestionTramite(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Bloquea la fila hasta el fin de la transacción. Rechaza con {@code motivo} si el estado no es uno de los
     * {@code admitidos}, y con {@link Motivo#VERSION_DESACTUALIZADA} si otro usuario lo cambió antes.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public EstadoPasantia bloquear(UUID tramite, long versionEsperada, Set<EstadoPasantia> admitidos, Motivo motivo) {
        EstadoYVersion actual = jdbc.sql("SELECT estado, version FROM pasantia WHERE id = :tramite FOR UPDATE")
            .param("tramite", tramite)
            .query((rs, fila) ->
                new EstadoYVersion(EstadoPasantia.valueOf(rs.getString("estado")), rs.getLong("version")))
            .optional()
            .filter(fila -> fila.estado() != EstadoPasantia.BORRADOR)
            .orElseThrow(TramiteNoEncontradoException::new);
        if (!admitidos.contains(actual.estado())) {
            throw new EdicionRechazadaException(motivo);
        }
        if (actual.version() != versionEsperada) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }
        return actual.estado();
    }

    /** Aplica una transición ya validada; el trámite debe estar bloqueado por {@link #bloquear}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void pasarA(UUID tramite, EstadoPasantia destino) {
        jdbc.sql("""
                UPDATE pasantia
                SET estado = :destino, version = version + 1, actualizado_en = now()
                WHERE id = :tramite
                """)
            .param("destino", destino.name())
            .param("tramite", tramite)
            .update();
    }

    private record EstadoYVersion(EstadoPasantia estado, long version) {}
}
