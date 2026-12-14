package ec.edu.uce.fq.pasantias.documento;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NombreSeguroTest {

    @Test
    void conservaSoloElNombreFinalSinCaracteresDeControl() {
        assertThat(CargaDocumentos.nombreSeguro("C:\\Users\\ana\\carta.pdf")).isEqualTo("carta.pdf");
        assertThat(CargaDocumentos.nombreSeguro("../../etc/plan.pdf")).isEqualTo("plan.pdf");
        assertThat(CargaDocumentos.nombreSeguro("pl\u0000an\n.pdf")).isEqualTo("plan.pdf");
        assertThat(CargaDocumentos.nombreSeguro("  ")).isEqualTo("documento.pdf");
        assertThat(CargaDocumentos.nombreSeguro(null)).isEqualTo("documento.pdf");
        assertThat(CargaDocumentos.nombreSeguro("a".repeat(300) + ".pdf")).hasSize(255).endsWith(".pdf");
    }
}
