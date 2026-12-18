package ec.edu.uce.fq.pasantias.aval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SemestreTest {

    @Test
    void escribeElNivelComoOrdinalApocopado() {
        assertThat(Semestre.enPalabras(1)).isEqualTo("primer");
        assertThat(Semestre.enPalabras(3)).isEqualTo("tercer");
        assertThat(Semestre.enPalabras(8)).isEqualTo("octavo");
        assertThat(Semestre.enPalabras(12)).isEqualTo("duodécimo");
        assertThatThrownBy(() -> Semestre.enPalabras(13)).isInstanceOf(IllegalArgumentException.class);
    }
}
