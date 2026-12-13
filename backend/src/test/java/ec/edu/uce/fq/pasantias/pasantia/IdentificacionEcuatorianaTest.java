package ec.edu.uce.fq.pasantias.pasantia;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class IdentificacionEcuatorianaTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "1712345675",     // cédula de Pichincha
        "0901234567",     // cédula de Guayas
        "3000000012",     // cédula de extranjero residente (provincia 30)
        "1712345675001",  // RUC de persona natural: cédula + establecimiento
        "1790012345001",  // RUC de sociedad
        "1760001230001"   // RUC de entidad pública
    })
    void aceptaCedulasYRucValidos(String identificacion) {
        assertThat(IdentificacionEcuatoriana.esValida(identificacion)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "1712345670",     // dígito verificador incorrecto
        "2512345675",     // provincia inexistente
        "1762345675",     // cédula con tercer dígito 6
        "171234567",      // nueve dígitos
        "171234567501",   // doce dígitos
        "17123456AB",     // letras
        "1712345675000",  // RUC natural sin establecimiento
        "1790012345000",  // RUC de sociedad sin establecimiento
        "1760001230000",  // RUC público sin establecimiento
        "1782345675001"   // tercer dígito 8: no corresponde a ningún tipo
    })
    void rechazaIdentificacionesInvalidas(String identificacion) {
        assertThat(IdentificacionEcuatoriana.esValida(identificacion)).isFalse();
    }
}
