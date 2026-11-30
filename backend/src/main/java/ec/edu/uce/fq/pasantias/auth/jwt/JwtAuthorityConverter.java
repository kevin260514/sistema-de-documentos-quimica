
package ec.edu.uce.fq.pasantias.auth.jwt;

import ec.edu.uce.fq.pasantias.usuario.Rol;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public final class JwtAuthorityConverter
        implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {

        if (jwt == null) {

            throw invalidToken();
        }

        Object passwordChangeRequired = jwt.getClaims()
            .get(JwtClaims.PASSWORD_CHANGE_REQUIRED);

        if (!(passwordChangeRequired instanceof Boolean required)) {

            throw invalidToken();
        }

        Object rolesClaim = jwt.getClaims()
            .get(JwtClaims.ROLES);

        if (!(rolesClaim instanceof Collection<?> roles)) {

            throw invalidToken();
        }

        if (roles.isEmpty()
            || roles.size() > Rol.values().length) {

            throw invalidToken();
        }

        Set<GrantedAuthority> authorities =
            new LinkedHashSet<>();

        Set<Rol> validatedRoles =
            new LinkedHashSet<>();

        for (Object roleValue : roles) {

            if (!(roleValue instanceof String roleName)) {

                throw invalidToken();
            }

            Rol role = validarRol(roleName);

            if (!validatedRoles.add(role)) {

                throw invalidToken();
            }

            authorities.add(
                new SimpleGrantedAuthority(
                    JwtClaims.ROLE_PREFIX + role.name()
                )
            );
        }

        if (required) {

            return List.of();
        }

        return List.copyOf(authorities);
    }

    private Rol validarRol(String roleName) {

        try {

            return Rol.valueOf(roleName);

        } catch (IllegalArgumentException exception) {

            throw invalidToken();
        }
    }

    private InvalidBearerTokenException invalidToken() {

        return new InvalidBearerTokenException(
            "Token de acceso invalido"
        );
    }
}
