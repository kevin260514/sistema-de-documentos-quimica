
package ec.edu.uce.fq.pasantias.persistence;

import ec.edu.uce.fq.pasantias.parametro.ParametroSistema;
import ec.edu.uce.fq.pasantias.parametro.ParametroSistemaRepository;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import ec.edu.uce.fq.pasantias.usuario.Usuario;
import ec.edu.uce.fq.pasantias.usuario.UsuarioRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ParametroSistemaRepositoryTest
        extends JpaIntegrationTestSupport {

    private static final String INTENTOS_BLOQUEO =
        "INTENTOS_BLOQUEO";

    private static final String BLOQUEO_MIN =
        "BLOQUEO_MIN";

    private static final String PARAMETRO_PRUEBA =
        "PARAMETRO_PRUEBA";

    @Autowired
    private ParametroSistemaRepository parametroRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private EntityManager entityManager;

    // Recuperacion de parametros

    @Test
    @DisplayName("Debe recuperar el parametro INTENTOS_BLOQUEO")
    void debeRecuperarIntentosBloqueo() {

        ParametroSistema parametro =
            buscarParametro(INTENTOS_BLOQUEO);

        assertAll(
            () -> assertEquals(
                INTENTOS_BLOQUEO,
                parametro.getClave()
            ),
            () -> assertEquals(
                "5",
                parametro.getValor()
            ),
            () -> assertNotNull(
                parametro.getDescripcion()
            ),
            () -> assertNotNull(
                parametro.getActualizadoEn()
            )
        );
    }

    @Test
    @DisplayName("Debe recuperar el parametro BLOQUEO_MIN")
    void debeRecuperarBloqueoMin() {

        ParametroSistema parametro =
            buscarParametro(BLOQUEO_MIN);

        assertAll(
            () -> assertEquals(
                BLOQUEO_MIN,
                parametro.getClave()
            ),
            () -> assertEquals(
                "15",
                parametro.getValor()
            ),
            () -> assertNotNull(
                parametro.getDescripcion()
            )
        );
    }

    @Test
    @DisplayName("Debe comprobar la existencia de los parametros iniciales")
    void debeComprobarExistenciaParametros() {

        assertAll(
            () -> assertTrue(
                parametroRepository.existsById(
                    INTENTOS_BLOQUEO
                )
            ),
            () -> assertTrue(
                parametroRepository.existsById(
                    BLOQUEO_MIN
                )
            ),
            () -> assertFalse(
                parametroRepository.existsById(
                    "INEXISTENTE"
                )
            )
        );
    }

    @Test
    @DisplayName("Debe devolver Optional vacio para un parametro inexistente")
    void debeDevolverOptionalVacio() {

        assertTrue(
            parametroRepository
                .findById("INEXISTENTE")
                .isEmpty()
        );
    }

    // Persistencia de parametros generales

    @Test
    @DisplayName("Debe persistir y recuperar un nuevo parametro")
    void debePersistirNuevoParametro() {

        Instant fecha = Instant.now()
            .truncatedTo(ChronoUnit.MICROS);

        ParametroSistema parametro = new ParametroSistema(
            PARAMETRO_PRUEBA,
            "true",
            "Parametro ficticio de prueba",
            null,
            fecha
        );

        parametroRepository.saveAndFlush(parametro);

        entityManager.clear();

        ParametroSistema recuperado =
            buscarParametro(PARAMETRO_PRUEBA);

        assertAll(
            () -> assertEquals(
                PARAMETRO_PRUEBA,
                recuperado.getClave()
            ),
            () -> assertEquals(
                "true",
                recuperado.getValor()
            ),
            () -> assertEquals(
                "Parametro ficticio de prueba",
                recuperado.getDescripcion()
            ),
            () -> assertNull(
                recuperado.getActualizadoPor()
            ),
            () -> assertEquals(
                fecha,
                recuperado.getActualizadoEn()
            )
        );
    }

    @Test
    @DisplayName("Debe permitir valores nulos en parametros generales")
    void debePermitirValorNulo() {

        ParametroSistema parametro = new ParametroSistema(
            PARAMETRO_PRUEBA,
            null,
            "Parametro opcional",
            null,
            Instant.now()
        );

        parametroRepository.saveAndFlush(parametro);

        entityManager.clear();

        assertNull(
            buscarParametro(PARAMETRO_PRUEBA)
                .getValor()
        );
    }

    // Actualizacion y trazabilidad

    @Test
    @DisplayName("Debe actualizar el valor de un parametro")
    void debeActualizarValor() {

        ParametroSistema parametro =
            buscarParametro(INTENTOS_BLOQUEO);

        Instant fechaActualizacion =
            siguienteFechaActualizacion(parametro);

        parametro.actualizarValor(
            "10",
            null,
            fechaActualizacion
        );

        parametroRepository.flush();

        entityManager.clear();

        ParametroSistema actualizado =
            buscarParametro(INTENTOS_BLOQUEO);

        assertAll(
            () -> assertEquals(
                "10",
                actualizado.getValor()
            ),
            () -> assertEquals(
                fechaActualizacion,
                actualizado.getActualizadoEn()
            )
        );
    }

    @Test
    @DisplayName("Debe registrar el usuario responsable de la actualizacion")
    void debeRegistrarResponsableActualizacion() {

        Usuario administrador =
            crearAdministrador();

        UUID administradorId =
            administrador.getId();

        ParametroSistema parametro =
            buscarParametro(BLOQUEO_MIN);

        Instant fechaActualizacion =
            siguienteFechaActualizacion(parametro);

        parametro.actualizarValor(
            "30",
            administrador,
            fechaActualizacion
        );

        parametroRepository.flush();

        entityManager.clear();

        ParametroSistema actualizado =
            buscarParametro(BLOQUEO_MIN);

        assertNotNull(
            actualizado.getActualizadoPor()
        );

        assertAll(
            () -> assertEquals(
                "30",
                actualizado.getValor()
            ),
            () -> assertEquals(
                administradorId,
                actualizado.getActualizadoPor().getId()
            ),
            () -> assertEquals(
                fechaActualizacion,
                actualizado.getActualizadoEn()
            )
        );
    }

    @Test
    @DisplayName("Debe actualizar la descripcion de un parametro")
    void debeActualizarDescripcion() {

        ParametroSistema parametro =
            buscarParametro(INTENTOS_BLOQUEO);

        String nuevaDescripcion =
            "Numero maximo de intentos fallidos";

        Instant fechaActualizacion =
            siguienteFechaActualizacion(parametro);

        parametro.actualizarDescripcion(
            nuevaDescripcion,
            null,
            fechaActualizacion
        );

        parametroRepository.flush();

        entityManager.clear();

        ParametroSistema actualizado =
            buscarParametro(INTENTOS_BLOQUEO);

        assertAll(
            () -> assertEquals(
                nuevaDescripcion,
                actualizado.getDescripcion()
            ),
            () -> assertEquals(
                "5",
                actualizado.getValor()
            ),
            () -> assertEquals(
                fechaActualizacion,
                actualizado.getActualizadoEn()
            )
        );
    }

    @Test
    @DisplayName("Debe rechazar una fecha de actualizacion anterior")
    void debeRechazarFechaAnterior() {

        ParametroSistema parametro =
            buscarParametro(BLOQUEO_MIN);

        Instant fechaAnterior =
            parametro.getActualizadoEn()
                .minusSeconds(60);

        assertThrows(
            IllegalArgumentException.class,
            () -> parametro.actualizarValor(
                "30",
                null,
                fechaAnterior
            )
        );

        assertEquals(
            "15",
            parametro.getValor()
        );
    }

    // V4: valores permitidos para P09

    @ParameterizedTest
    @ValueSource(strings = {
        "3",
        "5",
        "7",
        "10",
        "00005"
    })
    @DisplayName("Debe persistir valores validos para INTENTOS_BLOQUEO")
    void debePersistirIntentosValidos(
        String valor
    ) {

        comprobarValorValido(
            INTENTOS_BLOQUEO,
            valor
        );
    }

    // V4: valores permitidos para P10

    @ParameterizedTest
    @ValueSource(strings = {
        "5",
        "15",
        "30",
        "60",
        "000000015"
    })
    @DisplayName("Debe persistir valores validos para BLOQUEO_MIN")
    void debePersistirDuracionesValidas(
        String valor
    ) {

        comprobarValorValido(
            BLOQUEO_MIN,
            valor
        );
    }

    // V4: limites operativos P09

    @ParameterizedTest
    @ValueSource(strings = {
        "0",
        "1",
        "2",
        "11",
        "100",
        "32767",
        "32768",
        "99999"
    })
    @DisplayName("Debe rechazar intentos fuera del rango operativo")
    void debeRechazarIntentosFueraDeRango(
        String valor
    ) {

        comprobarValorInvalido(
            INTENTOS_BLOQUEO,
            valor
        );
    }

    // V4: limites operativos P10

    @ParameterizedTest
    @ValueSource(strings = {
        "0",
        "1",
        "4",
        "61",
        "120",
        "999999999"
    })
    @DisplayName("Debe rechazar duraciones fuera del rango operativo")
    void debeRechazarDuracionesFueraDeRango(
        String valor
    ) {

        comprobarValorInvalido(
            BLOQUEO_MIN,
            valor
        );
    }

    // V4: formatos invalidos P09

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        " 5",
        "5 ",
        "-5",
        "+5",
        "5.0",
        "abc",
        "000005",
        "5\n",
        "\uFF15"
    })
    @DisplayName("Debe rechazar formatos invalidos para INTENTOS_BLOQUEO")
    void debeRechazarFormatoInvalidoIntentos(
        String valor
    ) {

        comprobarValorInvalido(
            INTENTOS_BLOQUEO,
            valor
        );
    }

    // V4: formatos invalidos P10

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        " ",
        " 15",
        "15 ",
        "-15",
        "+15",
        "15.0",
        "abc",
        "0000000015",
        "15\n",
        "\uFF11\uFF15"
    })
    @DisplayName("Debe rechazar formatos invalidos para BLOQUEO_MIN")
    void debeRechazarFormatoInvalidoDuracion(
        String valor
    ) {

        comprobarValorInvalido(
            BLOQUEO_MIN,
            valor
        );
    }

    // Independencia de los parametros generales

    @Test
    @DisplayName("Los limites de autenticacion no deben afectar parametros generales")
    void noDebeRestringirParametrosGenerales() {

        ParametroSistema parametro = new ParametroSistema(
            PARAMETRO_PRUEBA,
            "99999999999999999999",
            "Parametro general fuera de los rangos de autenticacion",
            null,
            Instant.now()
        );

        parametroRepository.saveAndFlush(parametro);

        entityManager.clear();

        assertEquals(
            "99999999999999999999",
            buscarParametro(PARAMETRO_PRUEBA)
                .getValor()
        );
    }

    // Metodos auxiliares

    private ParametroSistema buscarParametro(
        String clave
    ) {

        return parametroRepository.findById(clave)
            .orElseThrow();
    }

    private Instant siguienteFechaActualizacion(
        ParametroSistema parametro
    ) {

        return parametro.getActualizadoEn()
            .plusSeconds(60);
    }

    private void comprobarValorValido(
        String clave,
        String valor
    ) {

        ParametroSistema parametro =
            buscarParametro(clave);

        parametro.actualizarValor(
            valor,
            null,
            siguienteFechaActualizacion(parametro)
        );

        parametroRepository.flush();

        entityManager.clear();

        ParametroSistema actualizado =
            buscarParametro(clave);

        assertEquals(
            valor,
            actualizado.getValor()
        );
    }

    private void comprobarValorInvalido(
        String clave,
        String valor
    ) {

        ParametroSistema parametro =
            buscarParametro(clave);

        parametro.actualizarValor(
            valor,
            null,
            siguienteFechaActualizacion(parametro)
        );

        assertThrows(
            DataIntegrityViolationException.class,
            () -> parametroRepository.flush()
        );
    }

    private Usuario crearAdministrador() {

        Usuario administrador = new Usuario(
            "0000000001",
            "Administrador",
            "Prueba",
            "admin@example.com",
            "hash-de-prueba",
            Instant.now()
        );

        administrador.asignarRol(Rol.ADMIN);

        return usuarioRepository.saveAndFlush(
            administrador
        );
    }
}
