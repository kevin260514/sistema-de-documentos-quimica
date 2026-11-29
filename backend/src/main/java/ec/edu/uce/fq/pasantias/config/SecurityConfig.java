package ec.edu.uce.fq.pasantias.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final int BCRYPT_COST = 12;

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            .csrf(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)

            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(
                    new HttpStatusEntryPoint(
                        HttpStatus.UNAUTHORIZED
                    )
                )
            )

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    "/actuator/health/**",
                    "/actuator/info"
                ).permitAll()

                .requestMatchers(
                    "/api/auth/**"
                ).permitAll()

                .requestMatchers(
                    "/api/docs/**",
                    "/api/swagger-ui/**",
                    "/api/swagger-ui.html"
                ).permitAll()

                .anyRequest().authenticated()
            );

        // TODO SPEC-005: incorporar validacion de JWT.

        return http.build();
    }

    /**
     * Configura el algoritmo de hashing de contrasenas.
     */
    @Bean
    PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder(BCRYPT_COST);
    }

    /**
     * Configuracion provisional del mecanismo
     * UserDetailsService.
     */
    @Bean
    UserDetailsService userDetailsService() {

        return username -> {
            throw new UsernameNotFoundException(
                "Credenciales invalidas"
            );
        };
    }
}
