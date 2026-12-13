package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Única comprobación de que el estudiante puede modificar una etapa de su trámite (RN3 y
 * {@link EstadoPasantia#etapaEditable()}): la usan la edición, la carga de documentos y el envío.
 */
@Component
public class BloqueoTramiteEditable {

    private final JdbcClient jdbc;

    public BloqueoTramiteEditable(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Comprobación previa sin bloqueo, para rechazar pronto antes de trabajo costoso. */
    public void comprobar(UUID usuario, UUID tramite, Etapa etapa) {
        validar(leer(usuario, tramite, false), etapa, null);
    }

    /**
     * Bloquea la fila hasta el fin de la transacción y valida propiedad, que la etapa sea la editable y, si se
     * indica, la versión que vio el cliente. Devuelve el estado bloqueado.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public EstadoPasantia bloquear(UUID usuario, UUID tramite, Etapa etapa, Long versionEsperada) {
        EstadoYVersion actual = leer(usuario, tramite, true);
        validar(actual, etapa, versionEsperada);
        return actual.estado();
    }

    /**
     * Bloquea el trámite propio comprobando solo la propiedad y la versión, para operaciones que valen fuera de las
     * etapas editables, como cancelarlo (SPEC-018). Devuelve el estado bloqueado.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public EstadoPasantia bloquearPropio(UUID usuario, UUID tramite, long versionEsperada) {
        EstadoYVersion actual = leer(usuario, tramite, true);
        if (actual.version() != versionEsperada) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }
        return actual.estado();
    }

    private EstadoYVersion leer(UUID usuario, UUID tramite, boolean bloquear) {
        return jdbc.sql("""
                SELECT p.estado, p.version
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                WHERE p.id = :tramite AND s.usuario_id = :usuario
                """ + (bloquear ? "FOR UPDATE OF p" : ""))
            .param("tramite", tramite)
            .param("usuario", usuario)
            .query((rs, fila) ->
                new EstadoYVersion(EstadoPasantia.valueOf(rs.getString("estado")), rs.getLong("version")))
            .optional()
            .orElseThrow(TramiteNoEncontradoException::new);
    }

    private static void validar(EstadoYVersion actual, Etapa etapa, Long versionEsperada) {
        if (actual.estado().etapaEditable().filter(etapa::equals).isEmpty()) {
            throw new EdicionRechazadaException(Motivo.TRAMITE_NO_EDITABLE);
        }
        if (versionEsperada != null && versionEsperada != actual.version()) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }
    }

    private record EstadoYVersion(EstadoPasantia estado, long version) {}
}
