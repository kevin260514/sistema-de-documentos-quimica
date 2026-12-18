package ec.edu.uce.fq.pasantias.documento.pdf;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * Imagen JPEG que el PDF incrusta tal cual (filtro DCTDecode), sin decodificarla. Solo se leen sus dimensiones y
 * canales del marcador SOF.
 */
public final class ImagenJpeg {

    private final byte[] datos;
    private final int ancho;
    private final int alto;
    private final int canales;

    private ImagenJpeg(byte[] datos, int ancho, int alto, int canales) {
        this.datos = datos;
        this.ancho = ancho;
        this.alto = alto;
        this.canales = canales;
    }

    /** Lee una imagen del classpath; si falta es un error de empaquetado, no de datos. */
    public static ImagenJpeg delRecurso(String ruta) {
        try (InputStream entrada = ImagenJpeg.class.getClassLoader().getResourceAsStream(ruta)) {
            if (entrada == null) {
                throw new IllegalStateException("Falta la imagen " + ruta + " en el classpath.");
            }
            return de(entrada.readAllBytes());
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    /** Acepta JPEG secuencial o progresivo en escala de grises o RGB, que todo lector de PDF muestra. */
    public static ImagenJpeg de(byte[] datos) {
        if (datos.length < 4 || u8(datos, 0) != 0xFF || u8(datos, 1) != 0xD8) {
            throw new IllegalArgumentException("La imagen no es un JPEG.");
        }
        int i = 2;
        while (i + 9 < datos.length) {
            if (u8(datos, i) != 0xFF) {
                throw new IllegalArgumentException("JPEG mal formado.");
            }
            int marca = u8(datos, i + 1);
            if (marca == 0xFF) {
                i++;
                continue;
            }
            if (marca == 0xC0 || marca == 0xC1 || marca == 0xC2) {
                int canales = u8(datos, i + 9);
                if (canales != 1 && canales != 3) {
                    throw new IllegalArgumentException("El JPEG debe ser en grises o RGB.");
                }
                return new ImagenJpeg(datos.clone(), u16(datos, i + 7), u16(datos, i + 5), canales);
            }
            i += 2 + u16(datos, i + 2);
        }
        throw new IllegalArgumentException("El JPEG no declara sus dimensiones.");
    }

    byte[] datos() {
        return datos;
    }

    int ancho() {
        return ancho;
    }

    int alto() {
        return alto;
    }

    String espacioDeColor() {
        return canales == 1 ? "/DeviceGray" : "/DeviceRGB";
    }

    private static int u8(byte[] datos, int posicion) {
        return datos[posicion] & 0xFF;
    }

    private static int u16(byte[] datos, int posicion) {
        return (u8(datos, posicion) << 8) | u8(datos, posicion + 1);
    }
}
