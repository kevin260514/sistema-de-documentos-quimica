
package ec.edu.uce.fq.pasantias.auth.service;

import ec.edu.uce.fq.pasantias.auth.exception.AuthConfigurationException;
import ec.edu.uce.fq.pasantias.auth.model.AuthParameters;
import ec.edu.uce.fq.pasantias.parametro.ParametroSistema;
import ec.edu.uce.fq.pasantias.parametro.ParametroSistemaRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Recupera y valida los parametros de
 * seguridad de autenticacion.
 *
 * Las restricciones de formato deben mantenerse
 * sincronizadas con PostgreSQL y la migracion V4.
 *
 * Los limites operativos se validan mediante
 * el modelo AuthParameters.
 */
@Service
public class AuthParameterService {

    private static final String INTENTOS_BLOQUEO =
        "INTENTOS_BLOQUEO";

    private static final String BLOQUEO_MIN =
        "BLOQUEO_MIN";

    private static final Pattern FORMATO_INTENTOS =
        Pattern.compile("[0-9]{1,5}");

    private static final Pattern FORMATO_BLOQUEO =
        Pattern.compile("[0-9]{1,9}");

    private final ParametroSistemaRepository
        parametroRepository;

    public AuthParameterService(
        ParametroSistemaRepository parametroRepository
    ) {

        this.parametroRepository = Objects.requireNonNull(
            parametroRepository,
            "parametroRepository"
        );
    }

    /**
     * Recupera la configuracion vigente.
     *
     * No utiliza valores predeterminados ante
     * configuraciones ausentes o invalidas.
     */
    @Transactional(readOnly = true)
    public AuthParameters obtenerParametros() {

        Map<String, ParametroSistema> parametros =
            parametroRepository.findAllById(
                List.of(
                    INTENTOS_BLOQUEO,
                    BLOQUEO_MIN
                )
            )
            .stream()
            .collect(
                Collectors.toMap(
                    ParametroSistema::getClave,
                    Function.identity()
                )
            );

        int intentosBloqueo = obtenerEntero(
            parametros,
            INTENTOS_BLOQUEO,
            FORMATO_INTENTOS
        );

        int bloqueoMinutos = obtenerEntero(
            parametros,
            BLOQUEO_MIN,
            FORMATO_BLOQUEO
        );

        return new AuthParameters(
            intentosBloqueo,
            bloqueoMinutos
        );
    }

    private int obtenerEntero(
        Map<String, ParametroSistema> parametros,
        String clave,
        Pattern formato
    ) {

        ParametroSistema parametro =
            parametros.get(clave);

        if (parametro == null) {

            throw new AuthConfigurationException(
                "Parametro de autenticacion inexistente: "
                    + clave
            );
        }

        String valor = parametro.getValor();

        if (valor == null
                || !formato.matcher(valor).matches()) {

            throw new AuthConfigurationException(
                "Formato numerico invalido para: "
                    + clave
            );
        }

        try {

            return Integer.parseInt(valor);

        } catch (NumberFormatException exception) {

            throw new AuthConfigurationException(
                "Valor numerico fuera del rango para: "
                    + clave
            );
        }
    }
}
