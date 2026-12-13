package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Única comprobación de que el estudiante puede modificar su trámite (RN3 y
 * {@link EstadoPasantia#admiteCambiosDelEstudiante()}): la usan la edición, la carga de documentos y el envío.
 */
@Component
public class BloqueoTramiteEditable {

    private final JdbcClient jdbc;

    public BloqueoTramiteEditable(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Comprobación previa sin bloqueo, para rechazar pronto antes de trabajo costoso. */
    public void comprobar(UUID usuario, UUID tramite) {
        validar(leer(usuario, tramite, false), null);
    }

    /**
     * Bloquea la fila hasta el fin de la transacción y valida propiedad, estado y, si se indica, la versión
     * que vio el cliente. Devuelve el estado bloqueado.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public EstadoPasantia bloquear(UUID usuario, UUID tramite, Long versionEsperada) {
        EstadoYVersion actual = leer(usuario, tramite, true);
        validar(actual, versionEsperada);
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

    private static void validar(EstadoYVersion actual, Long versionEsperada) {
        if (!actual.estado().admiteCambiosDelEstudiante()) {
            throw new EdicionRechazadaException(Motivo.TRAMITE_NO_EDITABLE);
        }
        if (versionEsperada != null && versionEsperada != actual.version()) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }
    }

    private record EstadoYVersion(EstadoPasantia estado, long version) {}
}
