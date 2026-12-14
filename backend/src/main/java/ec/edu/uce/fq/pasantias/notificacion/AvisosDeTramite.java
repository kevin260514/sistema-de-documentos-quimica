package ec.edu.uce.fq.pasantias.notificacion;

import ec.edu.uce.fq.pasantias.pasantia.TransicionTramite;
import ec.edu.uce.fq.pasantias.plazo.PlazoPorVencer;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registra los avisos de cada transición y del plazo por vencer (SPEC-020) en la misma transacción que los causa
 * (SPEC-017): si el cambio se deshace, el aviso también. El correo se envía después, desde la bandeja de salida ({@link EnvioCorreos}).
 */
@Component
class AvisosDeTramite {

    private final JdbcClient jdbc;

    AvisosDeTramite(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(TransicionTramite transicion) {
        Aviso.para(transicion.origen(), transicion.destino(), transicion.actor())
            .ifPresent(aviso -> registrar(transicion.tramite(), aviso));
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(PlazoPorVencer plazo) {
        registrar(plazo.tramite(), Aviso.plazoPorVencer(plazo.plazo()));
    }

    private void registrar(UUID tramite, Aviso aviso) {
        String destinatarios = switch (aviso.destinatario()) {
            case ESTUDIANTE -> """
                SELECT s.usuario_id FROM pasantia p JOIN estudiante s ON s.id = p.estudiante_id
                WHERE p.id = :tramite
                """;
            case SECRETARIO, SUBDECANO -> """
                SELECT u.id FROM usuario u JOIN usuario_rol r ON r.usuario_id = u.id
                WHERE r.rol = :rol AND u.activo
                """;
        };
        jdbc.sql("""
                INSERT INTO notificacion (id, usuario_id, pasantia_id, asunto, mensaje, rol_destinatario)
                SELECT gen_random_uuid(), destinatario.id, :tramite, :asunto, :mensaje, :rol
                FROM (%s) AS destinatario (id)
                """.formatted(destinatarios))
            .param("tramite", tramite)
            .param("asunto", aviso.asunto())
            .param("mensaje", aviso.mensajeSobre(nombreDelEstudiante(tramite)))
            .param("rol", aviso.destinatario().name())
            .update();
    }

    private String nombreDelEstudiante(UUID tramite) {
        return jdbc.sql("""
                SELECT u.nombres || ' ' || u.apellidos
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN usuario u ON u.id = s.usuario_id
                WHERE p.id = :tramite
                """)
            .param("tramite", tramite)
            .query(String.class)
            .single();
    }
}
