
package ec.edu.uce.fq.pasantias.auth.model;

public enum RefreshTokenRotationStatus {

    EXITOSO,

    TOKEN_INVALIDO,

    TOKEN_DESCONOCIDO,

    TOKEN_EXPIRADO,

    TOKEN_REVOCADO,

    TOKEN_REUTILIZADO,

    TOKEN_NO_EMITIDO,

    USUARIO_INEXISTENTE,

    USUARIO_INACTIVO,

    USUARIO_BLOQUEADO,

    ESTADO_USUARIO_INVALIDO
}
