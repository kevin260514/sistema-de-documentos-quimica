
package ec.edu.uce.fq.pasantias.auth.jwt;

import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

@Component
public final class JwtPasswordChangeAuthorizationManager
        implements AuthorizationManager<RequestAuthorizationContext> {

    @Override
    public AuthorizationDecision authorize(
        Supplier<? extends Authentication> authentication,
        RequestAuthorizationContext context
    ) {

        if (authentication == null) {

            return denegar();
        }

        Authentication currentAuthentication =
            authentication.get();

        if (!(currentAuthentication
                instanceof JwtAuthenticationToken jwtAuthentication)) {

            return denegar();
        }

        if (!jwtAuthentication.isAuthenticated()) {

            return denegar();
        }

        Object passwordChangeRequired =
            jwtAuthentication.getToken()
                .getClaims()
                .get(JwtClaims.PASSWORD_CHANGE_REQUIRED);

        if (!Boolean.FALSE.equals(passwordChangeRequired)) {

            return denegar();
        }

        return new AuthorizationDecision(true);
    }

    private AuthorizationDecision denegar() {

        return new AuthorizationDecision(false);
    }
}
