package ec.edu.uce.fq.pasantias.config;

import ec.edu.uce.fq.pasantias.auth.jwt.JwtAuthenticationEntryPoint;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtAuthorityConverter;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtPasswordChangeAuthorizationManager;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.web.csrf.CsrfFilter;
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
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

@Configuration
@EnableMethodSecurity
@Import(AuthHttpSecurity.class)
public class SecurityConfig {

    private static final int BCRYPT_COST = 12;

    /** Rol operativo: API de autenticación habilitada, rol exigido y contraseña temporal ya cambiada. */
    private static AuthorizationManager<RequestAuthorizationContext> accesoOperativo(
        String rol,
        boolean authApiEnabled,
        JwtPasswordChangeAuthorizationManager passwordChangeManager
    ) {
        return AuthorizationManagers.allOf(
            (authentication, context) -> new AuthorizationDecision(authApiEnabled),
            AuthorityAuthorizationManager.hasRole(rol),
            passwordChangeManager);
    }

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JwtDecoder jwtDecoder,
        JwtAuthenticationConverter jwtAuthenticationConverter,
        JwtPasswordChangeAuthorizationManager passwordChangeManager,
        DefaultBearerTokenResolver bearerTokenResolver,
        JwtAuthenticationEntryPoint authenticationEntryPoint,
        AuthHttpSecurity authHttpSecurity,
        @org.springframework.beans.factory.annotation.Value("${app.security.auth-api-enabled:false}") boolean authApiEnabled
    ) throws Exception {

        BearerTokenAccessDeniedHandler accessDeniedHandler =
            new BearerTokenAccessDeniedHandler();

        AuthorizationManager<RequestAuthorizationContext> accesoAdmin = AuthorizationManagers.allOf(
            (authentication, context) -> new AuthorizationDecision(authApiEnabled),
            AuthorityAuthorizationManager.hasRole("ADMIN")
        );
        AuthorizationManager<RequestAuthorizationContext> accesoEstudiante =
            accesoOperativo("ESTUDIANTE", authApiEnabled, passwordChangeManager);
        AuthorizationManager<RequestAuthorizationContext> accesoSecretario =
            accesoOperativo("SECRETARIO", authApiEnabled, passwordChangeManager);
        AuthorizationManager<RequestAuthorizationContext> accesoSubdecano =
            accesoOperativo("SUBDECANO", authApiEnabled, passwordChangeManager);
        // Avisos propios: cualquier cuenta con sesión y la contraseña temporal ya cambiada.
        AuthorizationManager<RequestAuthorizationContext> accesoCuenta = AuthorizationManagers.allOf(
            (authentication, context) -> new AuthorizationDecision(authApiEnabled), passwordChangeManager);

        http
            .cors(cors -> cors.configurationSource(authHttpSecurity.corsSource()))
            .csrf(csrf -> csrf
                .csrfTokenRepository(authHttpSecurity.csrfRepository())
                .requireCsrfProtectionMatcher(AuthHttpSecurity::requiresProtection))
            .addFilterBefore(authHttpSecurity.originFilter(), CsrfFilter.class)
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

                .requestMatchers(org.springframework.http.HttpMethod.GET,
                    "/api/auth/csrf").access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(authApiEnabled))
                .requestMatchers(org.springframework.http.HttpMethod.POST,
                    "/api/auth/login", "/api/auth/refresh").access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(authApiEnabled))
                .requestMatchers(org.springframework.http.HttpMethod.GET,
                    "/api/auth/me").access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(authApiEnabled && authentication.get() instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken jwt && jwt.isAuthenticated()))
                .requestMatchers(org.springframework.http.HttpMethod.POST,
                    "/api/auth/logout", "/api/auth/logout-all",
                    "/api/auth/change-password").access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(authApiEnabled && authentication.get() instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken jwt && jwt.isAuthenticated()))
                .requestMatchers("/api/auth/**").denyAll()
                .requestMatchers(HttpMethod.GET, "/api/admin/usuarios", "/api/admin/usuarios/{id}",
                    "/api/admin/usuarios/{id}/auditoria", "/api/admin/auditoria/usuarios/rechazos")
                .access(accesoAdmin)
                .requestMatchers(HttpMethod.PUT, "/api/admin/usuarios/{id}/datos-personales",
                    "/api/admin/usuarios/{id}/estado", "/api/admin/usuarios/{id}/roles",
                    "/api/admin/usuarios/{id}/contrasena-temporal")
                .access(accesoAdmin)
                .requestMatchers(HttpMethod.POST, "/api/admin/usuarios")
                .access(accesoAdmin)
                .requestMatchers("/api/admin/carreras", "/api/admin/carreras/{id}", "/api/admin/periodos",
                    "/api/admin/periodos/{id}/activo", "/api/admin/usuarios/{id}/ficha-estudiante")
                .access(accesoAdmin)
                .requestMatchers("/api/admin/**").denyAll()
                .requestMatchers("/api/pasantias/mias", "/api/pasantias/mias/**")
                .access(accesoEstudiante)
                .requestMatchers("/api/secretaria/**")
                .access(accesoSecretario)
                .requestMatchers("/api/subdecano/**")
                .access(accesoSubdecano)
                .requestMatchers("/api/notificaciones", "/api/notificaciones/**")
                .access(accesoCuenta)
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
