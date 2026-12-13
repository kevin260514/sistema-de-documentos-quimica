package ec.edu.uce.fq.pasantias.aval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.documento.pdf.ContenidoPdf;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlantillaAvalTest {

    private static final String PLANTILLA = """
        UNIVERSIDAD
        AVAL N.° {{numero}}
        ---
        Quito, {{fecha}}

        Certifica que {{estudiante}}
        realizó su pasantía.
        ---
        Subdecano(a)
        """;

    @Test
    void separaEncabezadoParrafosYCierreYReemplazaLosCampos() {
        ContenidoPdf contenido = PlantillaAval.componer(PLANTILLA, "Aval",
            Map.of("numero", "AVAL-FQ-2026-001", "fecha", "13 de diciembre de 2026", "estudiante", "Ana $1 Ruiz"));

        assertThat(contenido.encabezado()).containsExactly("UNIVERSIDAD", "AVAL N.° AVAL-FQ-2026-001");
        assertThat(contenido.parrafos())
            .containsExactly("Quito, 13 de diciembre de 2026", "Certifica que Ana $1 Ruiz\nrealizó su pasantía.");
        assertThat(contenido.cierre()).containsExactly("Subdecano(a)");
    }

    @Test
    void rechazaCamposDesconocidosYPlantillasSinTresSecciones() {
        assertThatThrownBy(() -> PlantillaAval.componer(PLANTILLA, "Aval", Map.of("numero", "1", "fecha", "hoy")))
            .hasMessageContaining("estudiante");
        assertThatThrownBy(() -> PlantillaAval.componer("solo texto", "Aval", Map.of()))
            .hasMessageContaining("encabezado, cuerpo y cierre");
    }
}
