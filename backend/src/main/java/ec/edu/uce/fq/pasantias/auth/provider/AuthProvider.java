
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthenticationOutcome;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Usuario;

import java.time.Instant;

/**
 * Define el contrato interno de verificacion
 * de los proveedores de autenticacion.
 *
 * Las implementaciones no deben gestionar
 * transacciones ni modificar el estado del usuario.
 *
 * El punto de entrada de autenticacion de la
 * aplicacion es AuthenticationService.
 */
public interface AuthProvider {

    /**
     * Identifica el origen de autenticacion
     * soportado por el proveedor.
     */
    AuthOrigen getOrigen();

    /**
     * Valida los limites tecnicos de las credenciales
     * antes de realizar operaciones adicionales.
     */
    boolean validarCredenciales(
        AuthCredentials credentials
    );

    /**
     * Evalua las credenciales de un usuario
     * previamente recuperado.
     *
     * No debe modificar el estado del usuario
     * ni realizar consultas adicionales al repositorio.
     *
     * Los rechazos esperados se representan mediante
     * AuthenticationOutcome.
     */
    AuthenticationOutcome evaluarCredenciales(
        AuthCredentials credentials,
        Usuario usuario,
        Instant ahora
    );
}
