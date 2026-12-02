
package ec.edu.uce.fq.pasantias.auth.persistence;

public enum RefreshTokenRevocationReason {

    ROTACION,
    REUTILIZACION,
    CIERRE_SESION,
    CIERRE_GLOBAL,
    CAMBIO_PASSWORD,
    CAMBIO_ROLES,
    USUARIO_DESACTIVADO,
    ESTADO_USUARIO_INVALIDO,
    ADMINISTRATIVA,
    LEGADO,
    MIGRACION
}
