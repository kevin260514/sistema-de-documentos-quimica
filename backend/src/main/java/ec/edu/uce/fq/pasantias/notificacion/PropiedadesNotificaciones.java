package ec.edu.uce.fq.pasantias.notificacion;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración de los avisos (SPEC-017). El envío lo programa {@code app.notificaciones.envio-cron}; con "-" queda
 * desactivado.
 *
 * @param urlAplicacion enlace que se incluye en cada correo
 * @param remitente     dirección From de los correos
 * @param maxIntentos   envíos fallidos tras los que el correo queda FALLIDO
 * @param lote          correos que se envían en cada pasada
 */
@ConfigurationProperties(prefix = "app.notificaciones")
public record PropiedadesNotificaciones(
    @DefaultValue("http://localhost:5173") String urlAplicacion,
    @DefaultValue("no-responder@pasantias-fq.local") String remitente,
    @DefaultValue("5") int maxIntentos,
    @DefaultValue("50") int lote
) {}
