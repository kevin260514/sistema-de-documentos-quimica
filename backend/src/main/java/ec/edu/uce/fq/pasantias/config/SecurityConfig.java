
package ec.edu.uce.fq.pasantias.config;

import ec.edu.uce.fq.pasantias.auth.jwt.JwtAuthenticationEntryPoint;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtAuthorityConverter;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtPasswordChangeAuthorizationManager;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final int BCRYPT_COST = 12;

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JwtDecoder jwtDecoder,
        JwtAuthenticationConverter jwtAuthenticationConverter,
        JwtPasswordChangeAuthorizationManager passwordChangeManager,
        DefaultBearerTokenResolver bearerTokenResolver,
        JwtAuthenticationEntryPoint authenticationEntryPoint
    ) throws Exception {

        BearerTokenAccessDeniedHandler accessDeniedHandler =
            new BearerTokenAccessDeniedHandler();

        http
            .csrf(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)

            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(
                    authenticationEntryPoint
                )
                .accessDeniedHandler(
                    accessDeniedHandler
                )
            )

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    "/actuator/health/**",
                    "/actuator/info"
                ).permitAll()

                .requestMatchers(
                    "/api/docs/**",
                    "/api/swagger-ui/**",
                    "/api/swagger-ui.html"
                ).permitAll()

                .anyRequest()
                .access(passwordChangeManager)
            )

            .oauth2ResourceServer(oauth2 -> oauth2

                .bearerTokenResolver(
                    bearerTokenResolver
                )

                .authenticationEntryPoint(
                    authenticationEntryPoint
                )

                .accessDeniedHandler(
                    accessDeniedHandler
                )

                .jwt(jwt -> jwt

                    .decoder(jwtDecoder)

                    .jwtAuthenticationConverter(
                        jwtAuthenticationConverter
                    )
                )
            );

        return http.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter(
        JwtAuthorityConverter authorityConverter
    ) {

        JwtAuthenticationConverter converter =
            new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(
            authorityConverter
        );

        return converter;
    }

    @Bean
    DefaultBearerTokenResolver bearerTokenResolver() {

        DefaultBearerTokenResolver resolver =
            new DefaultBearerTokenResolver();

        resolver.setAllowFormEncodedBodyParameter(false);

        resolver.setAllowUriQueryParameter(false);

        return resolver;
    }

    @Bean
    PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder(BCRYPT_COST);
    }

    @Bean
    UserDetailsService userDetailsService() {

        return username -> {

            throw new UsernameNotFoundException(
                "Credenciales invalidas"
            );
        };
    }
}
