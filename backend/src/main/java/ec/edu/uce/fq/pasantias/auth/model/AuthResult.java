
package ec.edu.uce.fq.pasantias.auth.model;

import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Representa el resultado de una verificacion
 * exitosa de credenciales.
 */
public record AuthResult(
    UUID usuarioId,
    String correo,
    Set<Rol> roles,
    AuthOrigen authOrigen,
    boolean debeCambiarPassword
) {

    public AuthResult {

        Objects.requireNonNull(usuarioId, "usuarioId");
        Objects.requireNonNull(authOrigen, "authOrigen");

        if (correo == null || correo.isBlank()) {
            throw new IllegalArgumentException(
                "El correo no puede estar vacio"
            );
        }

        roles = Set.copyOf(
            Objects.requireNonNull(roles, "roles")
        );
    }

    @Override
    public String toString() {
        return "AuthResult[REDACTED]";
    }
}
