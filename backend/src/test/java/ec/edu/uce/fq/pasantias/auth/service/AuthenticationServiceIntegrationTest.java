
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.AuthParameters;
import ec.edu.uce.fq.pasantias.auth.model.AuthResult;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AuthenticationServiceIntegrationTest
        extends JpaIntegrationTestSupport {

    private static final String CEDULA =
        "0000000001";

    private static final String CORREO =
        "auth-service@example.com";

    private static final String PASSWORD =
        "Password-de-prueba-2026";

    private static final String PASSWORD_INCORRECTO =
        "Password-incorrecto-2026";

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private AuthParameterService authParameterService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private Clock clock;

    private TransactionTemplate transactionTemplate;

    private AuthParameters parametros;

    private UUID usuarioId;

    @BeforeEach
    void prepararDatos() {

        transactionTemplate =
            new TransactionTemplate(transactionManager);

        parametros =
            authParameterService.obtenerParametros();

        usuarioId = transactionTemplate.execute(status -> {

            Usuario usuario = new Usuario(
                CEDULA,
                "Usuario",
                "Integracion",
                CORREO,
                passwordEncoder.encode(PASSWORD),
                clock.instant()
            );

            usuario.asignarRol(Rol.ESTUDIANTE);

            return usuarioRepository
                .saveAndFlush(usuario)
                .getId();
        });

        assertNotNull(usuarioId);
    }

    @AfterEach
    void limpiarDatos() {

        if (usuarioId == null) {

            return;
        }

        transactionTemplate.executeWithoutResult(status -> {

            usuarioRepository.deleteById(usuarioId);

            usuarioRepository.flush();
        });
    }

    // Autenticaciones exitosas

    @Test
    @DisplayName("Debe autenticar credenciales correctas")
    void debeAutenticarCredencialesCorrectas() {

        AuthResult resultado =
            authenticationService.autenticar(
                credencialesCorrectas()
            );

        assertAll(
            () -> assertEquals(
                usuarioId,
                resultado.usuarioId()
            ),
            () -> assertEquals(
                CORREO,
                resultado.correo()
            ),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                resultado.authOrigen()
            ),
            () -> assertEquals(
                Set.of(Rol.ESTUDIANTE),
                resultado.roles()
            )
        );
    }

    @Test
    @DisplayName("Debe persistir el ultimo acceso")
    void debePersistirUltimoAcceso() {

        Instant antes = clock.instant();

        authenticationService.autenticar(
            credencialesCorrectas()
        );

        Instant despues = clock.instant();

        EstadoUsuario estado =
            consultarEstadoUsuario();

        assertNotNull(estado.ultimoAcceso());

        assertAll(
            () -> assertFalse(
                estado.ultimoAcceso()
                    .isBefore(antes.minusMillis(1))
            ),
            () -> assertFalse(
                estado.ultimoAcceso()
                    .isAfter(despues.plusMillis(1))
            ),
            () -> assertEquals(
                0,
                estado.intentosFallidos()
            )
        );
    }

    @Test
    @DisplayName("Debe recuperar los roles asignados")
    void debeRecuperarRoles() {

        modificarUsuario(usuario -> {

            usuario.asignarRol(Rol.SECRETARIO);
            usuario.asignarRol(Rol.ADMIN);
        });

        AuthResult resultado =
            authenticationService.autenticar(
                credencialesCorrectas()
            );

        assertEquals(
            Set.of(
                Rol.ESTUDIANTE,
                Rol.SECRETARIO,
                Rol.ADMIN
            ),
            resultado.roles()
        );
    }

    @Test
    @DisplayName("Debe restablecer los intentos despues de un acceso exitoso")
    void debeRestablecerIntentosFallidos() {

        modificarUsuario(usuario -> {

            usuario.registrarIntentoFallido();
            usuario.registrarIntentoFallido();
        });

        authenticationService.autenticar(
            credencialesCorrectas()
        );

        EstadoUsuario estado =
            consultarEstadoUsuario();

        assertAll(
            () -> assertEquals(
                0,
                estado.intentosFallidos()
            ),
            () -> assertNull(
                estado.bloqueadoHasta()
            ),
            () -> assertNotNull(
                estado.ultimoAcceso()
            )
        );
    }

    // Intentos fallidos y bloqueo

    @Test
    @DisplayName("Debe persistir el intento fallido antes de comunicar el rechazo")
    void debePersistirIntentoFallido() {

        comprobarRechazo(
            credencialesIncorrectas()
        );

        EstadoUsuario estado =
            consultarEstadoUsuario();

        assertEquals(
            1,
            estado.intentosFallidos()
        );
    }

    @Test
    @DisplayName("Debe acumular intentos fallidos independientes")
    void debeAcumularIntentosFallidos() {

        assumeTrue(
            parametros.intentosBloqueo() >= 2
        );

        comprobarRechazo(
            credencialesIncorrectas()
        );

        comprobarRechazo(
            credencialesIncorrectas()
        );

        assertEquals(
            2,
            consultarEstadoUsuario()
                .intentosFallidos()
        );
    }

    @Test
    @DisplayName("Debe bloquear al alcanzar el umbral configurado")
    void debeBloquearAlAlcanzarUmbral() {

        prepararUsuarioAntesDelUmbral();

        Instant antes = clock.instant();

        comprobarRechazo(
            credencialesIncorrectas()
        );

        Instant despues = clock.instant();

        EstadoUsuario estado =
            consultarEstadoUsuario();

        assertNotNull(
            estado.bloqueadoHasta()
        );

        Instant bloqueoMinimo =
            antes.plus(
                parametros.duracionBloqueo()
            ).minusMillis(1);

        Instant bloqueoMaximo =
            despues.plus(
                parametros.duracionBloqueo()
            ).plusMillis(1);

        assertAll(
            () -> assertEquals(
                parametros.intentosBloqueo(),
                estado.intentosFallidos()
            ),
            () -> assertFalse(
                estado.bloqueadoHasta()
                    .isBefore(bloqueoMinimo)
            ),
            () -> assertFalse(
                estado.bloqueadoHasta()
                    .isAfter(bloqueoMaximo)
            )
        );
    }

    @Test
    @DisplayName("No debe autenticar una cuenta bloqueada aunque la contrasena sea correcta")
    void noDebeAutenticarCuentaBloqueada() {

        bloquearUsuario();

        EstadoUsuario antes =
            consultarEstadoUsuario();

        comprobarRechazo(
            credencialesCorrectas()
        );

        EstadoUsuario despues =
            consultarEstadoUsuario();

        assertEquals(antes, despues);
    }

    @Test
    @DisplayName("No debe incrementar intentos ni extender un bloqueo vigente")
    void noDebeExtenderBloqueoVigente() {

        bloquearUsuario();

        EstadoUsuario antes =
            consultarEstadoUsuario();

        comprobarRechazo(
            credencialesIncorrectas()
        );

        EstadoUsuario despues =
            consultarEstadoUsuario();

        assertEquals(antes, despues);
    }

    @Test
    @DisplayName("Debe permitir acceso despues de expirar el bloqueo")
    void debePermitirAccesoTrasExpiracion() {

        prepararBloqueoExpirado();

        AuthResult resultado =
            authenticationService.autenticar(
                credencialesCorrectas()
            );

        EstadoUsuario estado =
            consultarEstadoUsuario();

        assertAll(
            () -> assertEquals(
                usuarioId,
                resultado.usuarioId()
            ),
            () -> assertEquals(
                0,
                estado.intentosFallidos()
            ),
            () -> assertNull(
                estado.bloqueadoHasta()
            ),
            () -> assertNotNull(
                estado.ultimoAcceso()
            )
        );
    }

    @Test
    @DisplayName("Debe reiniciar el contador ante un intento fallido despues de expirar el bloqueo")
    void debeReiniciarContadorTrasExpiracion() {

        prepararBloqueoExpirado();

        comprobarRechazo(
            credencialesIncorrectas()
        );

        EstadoUsuario estado =
            consultarEstadoUsuario();

        assertEquals(
            1,
            estado.intentosFallidos()
        );

        if (parametros.intentosBloqueo() == 1) {

            assertNotNull(
                estado.bloqueadoHasta()
            );

        } else {

            assertNull(
                estado.bloqueadoHasta()
            );
        }
    }

    // Rechazos sin modificaciones

    @Test
    @DisplayName("No debe modificar una cuenta desactivada")
    void noDebeModificarCuentaDesactivada() {

        modificarUsuario(usuario -> {

            usuario.registrarIntentoFallido();
            usuario.desactivar();
        });

        EstadoUsuario antes =
            consultarEstadoUsuario();

        comprobarRechazo(
            credencialesCorrectas()
        );

        assertEquals(
            antes,
            consultarEstadoUsuario()
        );
    }

    @Test
    @DisplayName("Debe rechazar usuarios inexistentes")
    void debeRechazarUsuarioInexistente() {

        EstadoUsuario antes =
            consultarEstadoUsuario();

        comprobarRechazo(
            new AuthCredentials(
                "inexistente@example.com",
                PASSWORD
            )
        );

        assertEquals(
            antes,
            consultarEstadoUsuario()
        );
    }

    @Test
    @DisplayName("No debe incrementar intentos ante contrasenas demasiado largas")
    void noDebeIncrementarPorFormatoInvalido() {

        EstadoUsuario antes =
            consultarEstadoUsuario();

        comprobarRechazo(
            new AuthCredentials(
                CORREO,
                "a".repeat(73)
            )
        );

        assertEquals(
            antes,
            consultarEstadoUsuario()
        );
    }

    @Test
    @DisplayName("No debe incrementar intentos ante hashes incompatibles")
    void noDebeIncrementarPorHashIncompatible() {

        modificarUsuario(usuario ->
            usuario.cambiarPasswordHash(
                "hash-incompatible"
            )
        );

        EstadoUsuario antes =
            consultarEstadoUsuario();

        comprobarRechazo(
            credencialesCorrectas()
        );

        assertEquals(
            antes,
            consultarEstadoUsuario()
        );
    }

    // Identidad y conservacion de informacion

    @Test
    @DisplayName("Debe autenticar mediante un correo normalizado")
    void debeAutenticarCorreoNormalizado() {

        AuthResult resultado =
            authenticationService.autenticar(
                new AuthCredentials(
                    "  AUTH-SERVICE@EXAMPLE.COM  ",
                    PASSWORD
                )
            );

        assertEquals(
            CORREO,
            resultado.correo()
        );
    }

    @Test
    @DisplayName("Debe conservar el cambio obligatorio de contrasena")
    void debeConservarCambioObligatorio() {

        AuthResult resultado =
            authenticationService.autenticar(
                credencialesCorrectas()
            );

        assertTrue(
            resultado.debeCambiarPassword()
        );
    }

    @Test
    @DisplayName("No debe modificar automaticamente el hash almacenado")
    void noDebeModificarHashAlAutenticar() {

        EstadoUsuario antes =
            consultarEstadoUsuario();

        authenticationService.autenticar(
            credencialesCorrectas()
        );

        EstadoUsuario despues =
            consultarEstadoUsuario();

        assertTrue(
            Objects.equals(
                antes.passwordHash(),
                despues.passwordHash()
            ),
            "El hash almacenado no debe cambiar"
        );
    }

    // Proteccion de fronteras transaccionales

    @Test
    @DisplayName("Debe rechazar autenticaciones desde una transaccion externa")
    void debeRechazarTransaccionExterna() {

        EstadoUsuario antes =
            consultarEstadoUsuario();

        transactionTemplate.executeWithoutResult(status -> {

            assertTrue(
                TransactionSynchronizationManager
                    .isActualTransactionActive()
            );

            assertThrows(
                IllegalTransactionStateException.class,
                () -> authenticationService.autenticar(
                    credencialesIncorrectas()
                )
            );

            status.setRollbackOnly();
        });

        EstadoUsuario despues =
            consultarEstadoUsuario();

        assertEquals(antes, despues);
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    @DisplayName("Debe rechazar una transaccion externa que mantiene bloqueado al usuario")
    void debeRechazarTransaccionExternaConBloqueo() {

        EstadoUsuario antes =
            consultarEstadoUsuario();

        transactionTemplate.executeWithoutResult(status -> {

            Usuario usuarioBloqueado =
                usuarioRepository
                    .findByIdForUpdate(usuarioId)
                    .orElseThrow();

            assertEquals(
                usuarioId,
                usuarioBloqueado.getId()
            );

            assertTrue(
                TransactionSynchronizationManager
                    .isActualTransactionActive()
            );

            assertThrows(
                IllegalTransactionStateException.class,
                () -> authenticationService.autenticar(
                    credencialesCorrectas()
                )
            );

            status.setRollbackOnly();
        });

        EstadoUsuario despues =
            consultarEstadoUsuario();

        assertEquals(antes, despues);
    }

    @Test
    @DisplayName("Debe permitir autenticaciones despues de finalizar una transaccion externa")
    void debePermitirAutenticacionTrasFinalizarTransaccion() {

        transactionTemplate.executeWithoutResult(status -> {

            assertTrue(
                TransactionSynchronizationManager
                    .isActualTransactionActive()
            );

            status.setRollbackOnly();
        });

        assertFalse(
            TransactionSynchronizationManager
                .isActualTransactionActive()
        );

        AuthResult resultado =
            authenticationService.autenticar(
                credencialesCorrectas()
            );

        assertAll(
            () -> assertEquals(
                usuarioId,
                resultado.usuarioId()
            ),
            () -> assertNotNull(
                consultarEstadoUsuario()
                    .ultimoAcceso()
            )
        );
    }

    // Metodos auxiliares

    private AuthCredentials credencialesCorrectas() {

        return new AuthCredentials(
            CORREO,
            PASSWORD
        );
    }

    private AuthCredentials credencialesIncorrectas() {

        return new AuthCredentials(
            CORREO,
            PASSWORD_INCORRECTO
        );
    }

    private void comprobarRechazo(
        AuthCredentials credentials
    ) {

        InvalidCredentialsException exception =
            assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService.autenticar(
                    credentials
                )
            );

        assertEquals(
            "Credenciales invalidas",
            exception.getMessage()
        );
    }

    private void modificarUsuario(
        Consumer<Usuario> modificacion
    ) {

        transactionTemplate.executeWithoutResult(status -> {

            Usuario usuario =
                usuarioRepository.findById(usuarioId)
                    .orElseThrow();

            modificacion.accept(usuario);

            usuarioRepository.flush();
        });
    }

    private void prepararUsuarioAntesDelUmbral() {

        modificarUsuario(usuario -> {

            usuario.desbloquear();

            for (
                int i = 0;
                i < parametros.intentosBloqueo() - 1;
                i++
            ) {

                usuario.registrarIntentoFallido();
            }
        });
    }

    private void bloquearUsuario() {

        modificarUsuario(usuario -> {

            usuario.registrarIntentoFallido();

            usuario.bloquearHasta(
                clock.instant().plusSeconds(900)
            );
        });
    }

    private void prepararBloqueoExpirado() {

        modificarUsuario(usuario -> {

            usuario.registrarIntentoFallido();
            usuario.registrarIntentoFallido();

            usuario.bloquearHasta(
                clock.instant().minusSeconds(60)
            );
        });
    }

    private EstadoUsuario consultarEstadoUsuario() {

        return Objects.requireNonNull(
            transactionTemplate.execute(status -> {

                Usuario usuario =
                    usuarioRepository.findById(usuarioId)
                        .orElseThrow();

                return new EstadoUsuario(
                    usuario.getIntentosFallidos(),
                    usuario.getBloqueadoHasta(),
                    usuario.getUltimoAcceso(),
                    usuario.isActivo(),
                    usuario.isDebeCambiarPassword(),
                    usuario.getPasswordHash()
                );
            })
        );
    }

    private record EstadoUsuario(
        int intentosFallidos,
        Instant bloqueadoHasta,
        Instant ultimoAcceso,
        boolean activo,
        boolean debeCambiarPassword,
        String passwordHash
    ) {

        @Override
        public String toString() {

            return "EstadoUsuario[REDACTED]";
        }
    }
}
