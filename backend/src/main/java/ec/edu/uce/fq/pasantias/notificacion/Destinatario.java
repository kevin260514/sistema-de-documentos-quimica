package ec.edu.uce.fq.pasantias.notificacion;

/** A quién va un aviso. Coincide con {@code notificacion.rol_destinatario}; salvo ESTUDIANTE, es un rol de usuario. */
enum Destinatario {
    /** El dueño del trámite. */
    ESTUDIANTE,
    /** Todas las cuentas activas con el rol SECRETARIO. */
    SECRETARIO,
    /** Todas las cuentas activas con el rol SUBDECANO. */
    SUBDECANO
}
