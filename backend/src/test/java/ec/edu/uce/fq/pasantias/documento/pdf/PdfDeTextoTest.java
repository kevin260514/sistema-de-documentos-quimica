package ec.edu.uce.fq.pasantias.documento.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class PdfDeTextoTest {

    private static final ImagenJpeg ESCUDO = ImagenJpeg.delRecurso("pdf/escudo-fiq.jpg");
    private static final ContenidoPdf AVAL = new ContenidoPdf("Aval de pasantía", ESCUDO,
        List.of("UNIVERSIDAD CENTRAL DEL ECUADOR", "FACULTAD"), List.of("AVAL DE PASANTÍA", "N.° 1"),
        List.of("Quito, 13 de diciembre de 2026", "Certifica que María Ñáñez realizó su pasantía (240 horas)."),
        List.of("______________________________", "Subdecano(a)"));

    @Test
    void generaUnPdfCompletoYDeterminista() {
        byte[] pdf = PdfDeTexto.generar(AVAL);
        String texto = new String(pdf, StandardCharsets.ISO_8859_1);

        assertThat(texto).startsWith("%PDF-1.4").endsWith("%%EOF\n").contains("/Count 1", "/WinAnsiEncoding")
            .contains("/Filter /DCTDecode", "/Im1 Do", "P\\341gina 1 de 1");
        assertThat(PdfDeTexto.generar(AVAL)).isEqualTo(pdf);
    }

    @Test
    void sinEmblemaNoIncrustaImagen() {
        ContenidoPdf sinEscudo = new ContenidoPdf("Aval", null, List.of("UNIVERSIDAD"), List.of("AVAL"),
            List.of("Texto."), List.of("Firma"));

        assertThat(new String(PdfDeTexto.generar(sinEscudo), StandardCharsets.ISO_8859_1)).doesNotContain("/XObject");
    }

    @Test
    void leeLasDimensionesDelJpegYRechazaOtrosFormatos() {
        assertThat(ESCUDO.ancho()).isEqualTo(300);
        assertThat(ESCUDO.alto()).isEqualTo(300);
        assertThatThrownBy(() -> ImagenJpeg.de("%PDF-1.4".getBytes(StandardCharsets.US_ASCII)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void codificaElEspanolEnWindows1252YEscapaLosParentesis() {
        String texto = new String(PdfDeTexto.generar(AVAL), StandardCharsets.ISO_8859_1);

        // "Ñ" es 0xD1 (321 en octal) y "á" es 0xE1 (341) en Windows-1252.
        assertThat(texto).contains("Mar\\355a \\321\\341\\361ez", "\\(240 horas\\)");
        assertThat(PdfDeTexto.codificar("Emoji 😀")).isEqualTo("Emoji ?".getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    void ajustaLasLineasAlAnchoYCortaLasPalabrasDemasiadoLargas() {
        byte[] parrafo = PdfDeTexto.codificar("palabra ".repeat(200));
        List<byte[]> lineas = PdfDeTexto.ajustar(parrafo, Fuente.NORMAL, 11);

        assertThat(lineas).hasSizeGreaterThan(10)
            .allSatisfy(linea -> assertThat(Fuente.NORMAL.ancho(linea, 11)).isLessThanOrEqualTo(451.28));
        assertThat(PdfDeTexto.ajustar(PdfDeTexto.codificar("x".repeat(500)), Fuente.NORMAL, 11)).hasSizeGreaterThan(1);
    }

    @Test
    void abrePaginasNuevasCuandoElTextoNoCabe() {
        ContenidoPdf largo = new ContenidoPdf("Largo", null, List.of("UNIVERSIDAD"), List.of("TÍTULO"),
            Collections.nCopies(80, "Un párrafo con texto suficiente para ocupar espacio en la página."),
            List.of("Firma"));

        assertThat(new String(PdfDeTexto.generar(largo), StandardCharsets.ISO_8859_1))
            .contains("/Count 4", "P\\341gina 4 de 4");
    }
}
