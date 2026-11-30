
package ec.edu.uce.fq.pasantias.auth.jwt;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

@Component
public final class JwtAuthenticationEntryPoint
        implements AuthenticationEntryPoint {

    private static final String INVALID_TOKEN =
        "invalid_token";

    private static final String INVALID_REQUEST =
        "invalid_request";

    @Override
    public void commence(
        HttpServletRequest request,
        HttpServletResponse response,
        AuthenticationException exception
    ) {

        int status = HttpServletResponse.SC_UNAUTHORIZED;

        String challenge = "Bearer";

        if (exception instanceof
                OAuth2AuthenticationException oauthException) {

            String errorCode =
                oauthException.getError().getErrorCode();

            if (INVALID_REQUEST.equals(errorCode)) {

                status = HttpServletResponse.SC_BAD_REQUEST;

                challenge =
                    "Bearer error=\"invalid_request\"";

            } else {

                challenge =
                    "Bearer error=\"invalid_token\"";
            }
        }

        response.setStatus(status);

        response.setHeader(
            HttpHeaders.WWW_AUTHENTICATE,
            challenge
        );

        response.setHeader(
            HttpHeaders.CACHE_CONTROL,
            "no-store"
        );

        response.setHeader(
            HttpHeaders.PRAGMA,
            "no-cache"
        );
    }
}
