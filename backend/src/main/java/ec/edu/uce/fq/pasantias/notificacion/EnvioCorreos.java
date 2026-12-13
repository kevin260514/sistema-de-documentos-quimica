package ec.edu.uce.fq.pasantias.notificacion;

import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bandeja de salida de los avisos (SPEC-017): envía el correo de los avisos pendientes, el más antiguo primero.
 * Un fallo suma un intento; al llegar al máximo, el correo queda FALLIDO y el aviso sigue visible en el sistema.
 */
@Component
public class EnvioCorreos {

    private static final Logger LOG = LoggerFactory.getLogger(EnvioCorreos.class);

    private final JdbcClient jdbc;
    private final CanalCorreo canal;
    private final PropiedadesNotificaciones propiedades;

    public EnvioCorreos(JdbcClient jdbc, CanalCorreo canal, PropiedadesNotificaciones propiedades) {
        this.jdbc = jdbc;
        this.canal = canal;
        this.propiedades = propiedades;
    }

    /** SKIP LOCKED: dos instancias del backend no toman el mismo aviso. Devuelve cuántos correos salieron. */
    @Scheduled(cron = "${app.notificaciones.envio-cron:0 * * * * *}", zone = "America/Guayaquil")
    @Transactional(timeout = 120)
    public int enviarPendientes() {
        List<Pendiente> pendientes = jdbc.sql("""
                SELECT n.id, n.asunto, n.mensaje, n.correo_intentos, u.correo
                FROM notificacion n
                JOIN usuario u ON u.id = n.usuario_id
                WHERE n.correo_estado = 'PENDIENTE'
                ORDER BY n.creada_en, n.id
                LIMIT :lote
                FOR UPDATE OF n SKIP LOCKED
                """)
            .param("lote", propiedades.lote())
            .query((rs, fila) -> new Pendiente(rs.getObject("id", UUID.class), rs.getString("asunto"),
                rs.getString("mensaje"), rs.getInt("correo_intentos"), rs.getString("correo")))
            .list();
        int enviados = 0;
        for (Pendiente pendiente : pendientes) {
            if (enviar(pendiente)) {
                enviados++;
            }
        }
        return enviados;
    }

    private boolean enviar(Pendiente pendiente) {
        try {
            canal.enviar(pendiente.correo(), "Pasantías FQ: " + pendiente.asunto(), cuerpo(pendiente));
            jdbc.sql("UPDATE notificacion SET correo_estado = 'ENVIADO', correo_enviado_en = now() WHERE id = :id")
                .param("id", pendiente.id())
                .update();
            return true;
        } catch (RuntimeException error) {
            boolean agotado = pendiente.intentos() + 1 >= propiedades.maxIntentos();
            LOG.warn("No se pudo enviar el aviso {} (intento {}){}", pendiente.id(), pendiente.intentos() + 1,
                agotado ? "; no se reintentará" : "", error);
            jdbc.sql("""
                    UPDATE notificacion
                    SET correo_intentos = correo_intentos + 1,
                        correo_estado = CASE WHEN :agotado THEN 'FALLIDO' ELSE 'PENDIENTE' END
                    WHERE id = :id
                    """)
                .param("agotado", agotado)
                .param("id", pendiente.id())
                .update();
            return false;
        }
    }

    private String cuerpo(Pendiente pendiente) {
        return pendiente.mensaje() + "\n\nIngresa al sistema para ver el detalle: " + propiedades.urlAplicacion()
            + "\n\nEste es un mensaje automático del sistema de pasantías de la Facultad de Química. No lo respondas.";
    }

    private record Pendiente(UUID id, String asunto, String mensaje, int intentos, String correo) {}
}
