
package ec.edu.uce.fq.pasantias.auth.provider;

import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;

/**
 * Define el contrato de los proveedores de autenticacion.
 */
public interface AuthProvider {

    AuthOrigen getOrigen();

    AuthResult autenticar(AuthCredentials credentials);
}
