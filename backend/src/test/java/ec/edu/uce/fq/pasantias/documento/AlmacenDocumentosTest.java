package ec.edu.uce.fq.pasantias.documento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.config.AppProperties;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AlmacenDocumentosTest {

    private static final byte[] PDF = "%PDF-1.7\ncontenido de prueba\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @TempDir Path raiz;

    private AlmacenDocumentos almacen() {
        return new AlmacenDocumentos(new AppProperties(null, new AppProperties.Storage(raiz.toString(), 10)));
    }

    @Test
    void guardaElPdfConHashYTamanoCalculados() throws Exception {
        UUID tramite = UUID.randomUUID();

        var guardado = almacen().guardarPdf(tramite, new ByteArrayInputStream(PDF));

        assertThat(guardado.ruta()).startsWith(tramite + "/").endsWith(".pdf");
        assertThat(guardado.tamanoBytes()).isEqualTo(PDF.length);
        assertThat(guardado.hashSha256())
            .isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(PDF)));
        assertThat(Files.readAllBytes(almacen().ubicar(guardado.ruta()))).isEqualTo(PDF);
        assertThat(archivosEn(raiz.resolve(tramite.toString()))).isEqualTo(1);
    }

    @Test
    void rechazaContenidoQueNoEsPdfSinDejarArchivos() throws IOException {
        UUID tramite = UUID.randomUUID();

        assertThatThrownBy(() -> almacen().guardarPdf(tramite,
                new ByteArrayInputStream("<html>no es pdf</html>".getBytes(StandardCharsets.UTF_8))))
            .isInstanceOf(ArchivoInvalidoException.class);
        assertThatThrownBy(() -> almacen().guardarPdf(tramite, new ByteArrayInputStream(new byte[0])))
            .isInstanceOf(ArchivoInvalidoException.class);
        assertThat(archivosEn(raiz.resolve(tramite.toString()))).isZero();
    }

    @Test
    void descartarEliminaElArchivoGuardado() {
        var guardado = almacen().guardarPdf(UUID.randomUUID(), new ByteArrayInputStream(PDF));

        almacen().descartar(guardado.ruta());

        assertThat(almacen().ubicar(guardado.ruta())).doesNotExist();
    }

    @Test
    void noUbicaRutasFueraDelAlmacenamiento() {
        assertThatThrownBy(() -> almacen().ubicar("../fuera.pdf")).isInstanceOf(IllegalStateException.class);
    }

    private static long archivosEn(Path carpeta) throws IOException {
        try (Stream<Path> archivos = Files.list(carpeta)) {
            return archivos.count();
        }
    }
}
