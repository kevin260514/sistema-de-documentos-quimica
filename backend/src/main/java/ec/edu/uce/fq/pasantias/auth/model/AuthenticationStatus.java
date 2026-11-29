
package ec.edu.uce.fq.pasantias.auth.model;

/**
 * Representa los posibles resultados internos
 * del proceso de autenticacion.
 *
 * No debe exponerse directamente al cliente.
 */
public enum AuthenticationStatus {

    SUCCESS,

    INVALID_CREDENTIALS,

    INVALID_PASSWORD_FORMAT,

    USER_NOT_FOUND,

    ACCOUNT_DISABLED,

    ACCOUNT_LOCKED,

    ACCOUNT_NEWLY_LOCKED,

    INVALID_AUTH_ORIGIN,

    INVALID_PASSWORD_HASH
}
