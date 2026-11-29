
package ec.edu.uce.fq.pasantias.persistence;

import ec.edu.uce.fq.pasantias.usuario.AuthOrigen;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioRepositoryTest extends JpaIntegrationTestSupport {

    private static final String CEDULA = "0000000001";
    private static final String CORREO = "usuario@example.com";

    // Valor ficticio exclusivo de las pruebas de persistencia.
    private static final String PASSWORD_HASH = "hash-de-prueba";

    private static final Instant FECHA_CREACION =
        Instant.parse("2026-11-29T12:00:00Z");

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("Debe persistir y recuperar un usuario mediante UUID")
    void debePersistirYRecuperarUsuario() {

        // Arrange
        Usuario usuario = crearUsuario(CEDULA, CORREO);

        // Act
        UUID id = guardarUsuario(usuario);

        Usuario recuperado = usuarioRepository.findById(id)
            .orElseThrow();

        // Assert
        assertAll(
            () -> assertNotNull(recuperado.getId()),
            () -> assertEquals(id, recuperado.getId()),
            () -> assertEquals(CEDULA, recuperado.getCedula()),
            () -> assertEquals(CORREO, recuperado.getCorreo()),
            () -> assertEquals("Usuario", recuperado.getNombres()),
            () -> assertEquals("Prueba", recuperado.getApellidos()),
            () -> assertEquals(
                PASSWORD_HASH,
                recuperado.getPasswordHash()
            ),
            () -> assertEquals(
                FECHA_CREACION,
                recuperado.getCreadoEn()
            )
        );
    }

    @Test
    @DisplayName("Debe conservar los valores iniciales de autenticacion")
    void debeConservarValoresIniciales() {

        UUID id = guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        Usuario recuperado = usuarioRepository.findById(id)
            .orElseThrow();

        assertAll(
            () -> assertTrue(recuperado.isActivo()),
            () -> assertTrue(recuperado.isDebeCambiarPassword()),
            () -> assertEquals(
                AuthOrigen.LOCAL,
                recuperado.getAuthOrigen()
            ),
            () -> assertEquals(
                0,
                recuperado.getIntentosFallidos()
            ),
            () -> assertNull(recuperado.getBloqueadoHasta()),
            () -> assertNull(recuperado.getUltimoAcceso())
        );
    }

    @Test
    @DisplayName("Debe encontrar un usuario por cedula")
    void debeEncontrarUsuarioPorCedula() {

        UUID id = guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        Usuario encontrado = usuarioRepository
            .findByCedula(CEDULA)
            .orElseThrow();

        assertEquals(id, encontrado.getId());
    }

    @Test
    @DisplayName("Debe encontrar un usuario ignorando mayusculas del correo")
    void debeEncontrarUsuarioPorCorreoIgnoreCase() {

        UUID id = guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        Usuario encontrado = usuarioRepository
            .findByCorreoIgnoreCase(
                CORREO.toUpperCase(Locale.ROOT)
            )
            .orElseThrow();

        assertEquals(id, encontrado.getId());
    }

    @Test
    @DisplayName("Debe comprobar la existencia de una cedula")
    void debeComprobarExistenciaCedula() {

        guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        assertAll(
            () -> assertTrue(
                usuarioRepository.existsByCedula(CEDULA)
            ),
            () -> assertFalse(
                usuarioRepository.existsByCedula("0000000099")
            )
        );
    }

    @Test
    @DisplayName("Debe comprobar la existencia de un correo sin distinguir mayusculas")
    void debeComprobarExistenciaCorreo() {

        guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        assertAll(
            () -> assertTrue(
                usuarioRepository.existsByCorreoIgnoreCase(
                    CORREO.toUpperCase(Locale.ROOT)
                )
            ),
            () -> assertFalse(
                usuarioRepository.existsByCorreoIgnoreCase(
                    "inexistente@example.com"
                )
            )
        );
    }

    @Test
    @DisplayName("Debe persistir multiples roles sin duplicados")
    void debePersistirRolesSinDuplicados() {

        Usuario usuario = crearUsuario(CEDULA, CORREO);

        usuario.asignarRol(Rol.SECRETARIO);
        usuario.asignarRol(Rol.ADMIN);
        usuario.asignarRol(Rol.SECRETARIO);

        UUID id = guardarUsuario(usuario);

        Usuario recuperado = usuarioRepository
            .findByIdWithRoles(id)
            .orElseThrow();

        assertEquals(
            Set.of(Rol.SECRETARIO, Rol.ADMIN),
            recuperado.getRoles()
        );
    }

    @Test
    @DisplayName("Debe recuperar los roles mediante la consulta por correo")
    void debeRecuperarUsuarioConRolesPorCorreo() {

        Usuario usuario = crearUsuario(CEDULA, CORREO);

        usuario.asignarRol(Rol.ESTUDIANTE);

        guardarUsuario(usuario);

        Usuario recuperado = usuarioRepository
            .findByCorreoWithRoles(
                CORREO.toUpperCase(Locale.ROOT)
            )
            .orElseThrow();

        // Desvincular la entidad para comprobar que los
        // roles fueron cargados mediante EntityGraph.
        entityManager.clear();

        assertEquals(
            Set.of(Rol.ESTUDIANTE),
            recuperado.getRoles()
        );
    }

    @Test
    @DisplayName("Debe recuperar los roles mediante la consulta por UUID")
    void debeRecuperarUsuarioConRolesPorId() {

        Usuario usuario = crearUsuario(CEDULA, CORREO);

        usuario.asignarRol(Rol.SUBDECANO);

        UUID id = guardarUsuario(usuario);

        Usuario recuperado = usuarioRepository
            .findByIdWithRoles(id)
            .orElseThrow();

        entityManager.clear();

        assertEquals(
            Set.of(Rol.SUBDECANO),
            recuperado.getRoles()
        );
    }

    @Test
    @DisplayName("Debe rechazar una cedula duplicada")
    void debeRechazarCedulaDuplicada() {

        guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        Usuario duplicado = crearUsuario(
            CEDULA,
            "otro@example.com"
        );

        assertThrows(
            DataIntegrityViolationException.class,
            () -> usuarioRepository.saveAndFlush(duplicado)
        );
    }

    @Test
    @DisplayName("Debe rechazar un correo duplicado")
    void debeRechazarCorreoDuplicado() {

        guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        Usuario duplicado = crearUsuario(
            "0000000002",
            CORREO.toUpperCase(Locale.ROOT)
        );

        assertThrows(
            DataIntegrityViolationException.class,
            () -> usuarioRepository.saveAndFlush(duplicado)
        );
    }

    @Test
    @DisplayName("Debe persistir la desactivacion de un usuario")
    void debePersistirDesactivacion() {

        UUID id = guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        Usuario usuario = usuarioRepository
            .findById(id)
            .orElseThrow();

        usuario.desactivar();

        usuarioRepository.flush();
        entityManager.clear();

        Usuario recuperado = usuarioRepository
            .findById(id)
            .orElseThrow();

        assertFalse(recuperado.isActivo());
    }

    @Test
    @DisplayName("Debe persistir los intentos fallidos de autenticacion")
    void debePersistirIntentosFallidos() {

        UUID id = guardarUsuario(
            crearUsuario(CEDULA, CORREO)
        );

        Usuario usuario = usuarioRepository
            .findById(id)
            .orElseThrow();

        usuario.registrarIntentoFallido();
        usuario.registrarIntentoFallido();

        usuarioRepository.flush();
        entityManager.clear();

        Usuario recuperado = usuarioRepository
            .findById(id)
            .orElseThrow();

        assertEquals(
            2,
            recuperado.getIntentosFallidos()
        );
    }

    @Test
    @DisplayName("Debe devolver un Optional vacio para usuarios inexistentes")
    void debeDevolverOptionalVacio() {

        assertAll(
            () -> assertTrue(
                usuarioRepository.findById(
                    UUID.randomUUID()
                ).isEmpty()
            ),
            () -> assertTrue(
                usuarioRepository.findByCedula(
                    "0000000099"
                ).isEmpty()
            ),
            () -> assertTrue(
                usuarioRepository.findByCorreoIgnoreCase(
                    "inexistente@example.com"
                ).isEmpty()
            )
        );
    }

    // Metodos auxiliares

    private Usuario crearUsuario(
        String cedula,
        String correo
    ) {
        return new Usuario(
            cedula,
            "Usuario",
            "Prueba",
            correo,
            PASSWORD_HASH,
            FECHA_CREACION
        );
    }

    private UUID guardarUsuario(Usuario usuario) {

        Usuario persistido = usuarioRepository
            .saveAndFlush(usuario);

        UUID id = persistido.getId();

        entityManager.clear();

        return id;
    }
}
