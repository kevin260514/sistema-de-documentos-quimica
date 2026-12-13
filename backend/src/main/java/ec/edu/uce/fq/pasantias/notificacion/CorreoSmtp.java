package ec.edu.uce.fq.pasantias.notificacion;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Envía por el servidor configurado en {@code spring.mail.*} (Mailpit en desarrollo). */
@Component
class CorreoSmtp implements CanalCorreo {

    private final JavaMailSender correo;
    private final PropiedadesNotificaciones propiedades;

    CorreoSmtp(JavaMailSender correo, PropiedadesNotificaciones propiedades) {
        this.correo = correo;
        this.propiedades = propiedades;
    }

    @Override
    public void enviar(String para, String asunto, String cuerpo) {
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(propiedades.remitente());
        mensaje.setTo(para);
        mensaje.setSubject(asunto);
        mensaje.setText(cuerpo);
        correo.send(mensaje);
    }
}
