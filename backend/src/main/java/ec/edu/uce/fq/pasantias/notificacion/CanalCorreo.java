package ec.edu.uce.fq.pasantias.notificacion;

/** Envío de un correo de texto. Separado del SMTP para poder probar la bandeja de salida sin servidor de correo. */
public interface CanalCorreo {

    /** Lanza una excepción si el correo no se pudo entregar al servidor. */
    void enviar(String para, String asunto, String cuerpo);
}
