package ec.edu.uce.fq.pasantias.documento;

import ec.edu.uce.fq.pasantias.config.AppProperties;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Guarda los PDF del trámite bajo {@code app.storage.path} con nombres generados por el sistema.
 * Ninguna ruta se construye con datos del cliente.
 */
@Component
public class AlmacenDocumentos {

    private static final Logger LOG = LoggerFactory.getLogger(AlmacenDocumentos.class);
    private static final byte[] FIRMA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final Path raiz;
    private final int maximoMb;

    public AlmacenDocumentos(AppProperties propiedades) {
        this.raiz = Path.of(propiedades.storage().path()).toAbsolutePath().normalize();
        this.maximoMb = propiedades.storage().maxArchivoMb();
    }

    /** Rechaza antes de leer el contenido un archivo que supera {@code app.storage.max-archivo-mb}. */
    public void verificarTamano(long bytes) {
        if (bytes > maximoMb * 1024L * 1024L) {
            throw new ArchivoDemasiadoGrandeException(maximoMb);
        }
    }

    /** Verifica la firma PDF, calcula el SHA-256 y deja el archivo en su ubicación definitiva. */
    public ArchivoGuardado guardarPdf(UUID tramite, InputStream contenido) {
        Path carpeta = raiz.resolve(tramite.toString());
        Path temporal = null;
        try {
            Files.createDirectories(carpeta);
            temporal = Files.createTempFile(carpeta, "subida-", ".tmp");
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            long tamano;
            try (InputStream entrada = new DigestInputStream(new BufferedInputStream(contenido), sha256);
                 OutputStream salida = Files.newOutputStream(temporal)) {
                byte[] cabecera = entrada.readNBytes(FIRMA_PDF.length);
                if (!Arrays.equals(cabecera, FIRMA_PDF)) {
                    throw new ArchivoInvalidoException("El archivo debe ser un PDF.");
                }
                salida.write(cabecera);
                tamano = cabecera.length + entrada.transferTo(salida);
            }
            String nombre = tramite + "/" + UUID.randomUUID() + ".pdf";
            Files.move(temporal, raiz.resolve(nombre), StandardCopyOption.ATOMIC_MOVE);
            return new ArchivoGuardado(nombre, tamano, HexFormat.of().formatHex(sha256.digest()));
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo guardar el documento.", error);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 no está disponible.", error);
        } finally {
            descartarTemporal(temporal);
        }
    }

    public Path ubicar(String rutaRelativa) {
        Path archivo = raiz.resolve(rutaRelativa).normalize();
        if (!archivo.startsWith(raiz)) {
            throw new IllegalStateException("Ruta de documento fuera del almacenamiento.");
        }
        return archivo;
    }

    /** Elimina un archivo cuya fila no llegó a guardarse. Un fallo deja un huérfano registrado en el log. */
    public void descartar(String rutaRelativa) {
        descartarTemporal(ubicar(rutaRelativa));
    }

    private static void descartarTemporal(Path archivo) {
        if (archivo == null) {
            return;
        }
        try {
            Files.deleteIfExists(archivo);
        } catch (IOException error) {
            LOG.warn("No se pudo eliminar el archivo huérfano {}", archivo, error);
        }
    }

    /** {@code ruta} es relativa a la raíz del almacenamiento. */
    public record ArchivoGuardado(String ruta, long tamanoBytes, String hashSha256) {}
}
