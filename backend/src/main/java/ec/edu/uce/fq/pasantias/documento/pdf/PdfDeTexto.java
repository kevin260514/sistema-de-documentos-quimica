package ec.edu.uce.fq.pasantias.documento.pdf;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Escribe un {@link ContenidoPdf} como PDF 1.4 en A4 con las fuentes estándar Helvetica, sin dependencias externas.
 * El texto se codifica en Windows-1252 (WinAnsiEncoding), que cubre el español; otros caracteres se sustituyen
 * por "?". La salida es determinista: el mismo contenido produce los mismos bytes.
 */
public final class PdfDeTexto {

    private static final double ANCHO_PAGINA = 595.28;
    private static final double ALTO_PAGINA = 841.89;
    private static final double MARGEN = 72;
    private static final double ANCHO_UTIL = ANCHO_PAGINA - 2 * MARGEN;
    private static final double TAMANO_ENCABEZADO = 13;
    private static final double TAMANO_TEXTO = 11;
    private static final double INTERLINEA_ENCABEZADO = 19;
    private static final double INTERLINEA_TEXTO = 16;
    private static final double SEPARACION_PARRAFOS = 10;
    private static final double SEPARACION_ENCABEZADO = 28;
    private static final double ESPACIO_PARA_FIRMA = 64;
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private PdfDeTexto() {}

    public static byte[] generar(ContenidoPdf contenido) {
        Maquetador maquetador = new Maquetador();
        for (String linea : contenido.encabezado()) {
            maquetador.lineaCentrada(linea, Fuente.NEGRITA, TAMANO_ENCABEZADO, INTERLINEA_ENCABEZADO);
        }
        maquetador.espacio(SEPARACION_ENCABEZADO);
        for (String parrafo : contenido.parrafos()) {
            for (byte[] linea : ajustar(codificar(parrafo), Fuente.NORMAL, TAMANO_TEXTO)) {
                maquetador.linea(linea, Fuente.NORMAL, TAMANO_TEXTO, MARGEN, INTERLINEA_TEXTO);
            }
            maquetador.espacio(SEPARACION_PARRAFOS);
        }
        maquetador.mantenerJuntas(ESPACIO_PARA_FIRMA + contenido.cierre().size() * INTERLINEA_TEXTO);
        maquetador.espacio(ESPACIO_PARA_FIRMA);
        for (String linea : contenido.cierre()) {
            maquetador.lineaCentrada(linea, Fuente.NORMAL, TAMANO_TEXTO, INTERLINEA_TEXTO);
        }
        return new Escritor().escribir(contenido.titulo(), maquetador.paginas());
    }

    static byte[] codificar(String texto) {
        CharsetEncoder codificador = WINDOWS_1252.newEncoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
            .replaceWith(new byte[] {'?'});
        try {
            ByteBuffer bytes = codificador.encode(CharBuffer.wrap(texto.replaceAll("\\s+", " ").strip()));
            byte[] resultado = new byte[bytes.remaining()];
            bytes.get(resultado);
            return resultado;
        } catch (CharacterCodingException error) {
            throw new IllegalStateException("Windows-1252 debería reemplazar los caracteres que no admite.", error);
        }
    }

    /** Reparte las palabras en líneas que caben en el ancho útil; una palabra más larga que la línea se corta. */
    static List<byte[]> ajustar(byte[] texto, Fuente fuente, double tamano) {
        List<byte[]> lineas = new ArrayList<>();
        ByteArrayOutputStream actual = new ByteArrayOutputStream();
        for (byte[] palabra : palabras(texto)) {
            byte[] candidata = actual.size() == 0 ? palabra : unir(actual.toByteArray(), palabra);
            if (fuente.ancho(candidata, tamano) <= ANCHO_UTIL) {
                actual.reset();
                actual.writeBytes(candidata);
                continue;
            }
            if (actual.size() > 0) {
                lineas.add(actual.toByteArray());
                actual.reset();
            }
            byte[] resto = palabra;
            while (fuente.ancho(resto, tamano) > ANCHO_UTIL) {
                int corte = caben(resto, fuente, tamano);
                lineas.add(Arrays.copyOfRange(resto, 0, corte));
                resto = Arrays.copyOfRange(resto, corte, resto.length);
            }
            actual.writeBytes(resto);
        }
        if (actual.size() > 0) {
            lineas.add(actual.toByteArray());
        }
        return lineas;
    }

    private static List<byte[]> palabras(byte[] texto) {
        List<byte[]> palabras = new ArrayList<>();
        int inicio = 0;
        for (int i = 0; i <= texto.length; i++) {
            if (i == texto.length || texto[i] == ' ') {
                if (i > inicio) {
                    palabras.add(Arrays.copyOfRange(texto, inicio, i));
                }
                inicio = i + 1;
            }
        }
        return palabras;
    }

    private static byte[] unir(byte[] linea, byte[] palabra) {
        byte[] unida = Arrays.copyOf(linea, linea.length + 1 + palabra.length);
        unida[linea.length] = ' ';
        System.arraycopy(palabra, 0, unida, linea.length + 1, palabra.length);
        return unida;
    }

    private static int caben(byte[] texto, Fuente fuente, double tamano) {
        int cantidad = 1;
        while (cantidad < texto.length
            && fuente.ancho(Arrays.copyOf(texto, cantidad + 1), tamano) <= ANCHO_UTIL) {
            cantidad++;
        }
        return cantidad;
    }

    /** Coloca las líneas de arriba abajo y abre una página nueva cuando la actual se llena. */
    private static final class Maquetador {

        private final List<StringBuilder> paginas = new ArrayList<>();
        private StringBuilder pagina;
        private double y;

        Maquetador() {
            nuevaPagina();
        }

        void lineaCentrada(String texto, Fuente fuente, double tamano, double interlinea) {
            for (byte[] linea : ajustar(codificar(texto), fuente, tamano)) {
                double x = MARGEN + (ANCHO_UTIL - fuente.ancho(linea, tamano)) / 2;
                linea(linea, fuente, tamano, x, interlinea);
            }
        }

        void linea(byte[] texto, Fuente fuente, double tamano, double x, double interlinea) {
            if (y - interlinea < MARGEN) {
                nuevaPagina();
            }
            y -= interlinea;
            pagina.append("BT /").append(fuente.recurso()).append(' ').append(numero(tamano)).append(" Tf ")
                .append(numero(x)).append(' ').append(numero(y)).append(" Td (")
                .append(cadena(texto)).append(") Tj ET\n");
        }

        void espacio(double alto) {
            y -= alto;
        }

        /** Si lo que sigue no cabe en la página, empieza otra para no separarlo. */
        void mantenerJuntas(double alto) {
            if (y - alto < MARGEN) {
                nuevaPagina();
            }
        }

        List<String> paginas() {
            return paginas.stream().map(StringBuilder::toString).toList();
        }

        private void nuevaPagina() {
            pagina = new StringBuilder();
            paginas.add(pagina);
            y = ALTO_PAGINA - MARGEN;
        }

        /** Los bytes de Windows-1252 se escriben como escapes octales para que el contenido sea ASCII. */
        private static String cadena(byte[] texto) {
            StringBuilder salida = new StringBuilder(texto.length);
            for (byte caracter : texto) {
                int codigo = caracter & 0xFF;
                if (codigo == '(' || codigo == ')' || codigo == '\\') {
                    salida.append('\\').append((char) codigo);
                } else if (codigo < 32 || codigo > 126) {
                    salida.append(String.format(Locale.ROOT, "\\%03o", codigo));
                } else {
                    salida.append((char) codigo);
                }
            }
            return salida.toString();
        }
    }

    /** Serializa objetos, tabla xref y trailer, llevando la posición de cada objeto. */
    private static final class Escritor {

        private final ByteArrayOutputStream salida = new ByteArrayOutputStream();
        private final List<Integer> posiciones = new ArrayList<>();

        byte[] escribir(String titulo, List<String> paginas) {
            ascii("%PDF-1.4\n%âãÏÓ\n");
            int primeraPagina = 5;
            StringBuilder hijos = new StringBuilder();
            for (int i = 0; i < paginas.size(); i++) {
                hijos.append(primeraPagina + 2 * i).append(" 0 R ");
            }
            objeto("<< /Type /Catalog /Pages 2 0 R >>");
            objeto("<< /Type /Pages /Kids [" + hijos.toString().strip() + "] /Count " + paginas.size() + " >>");
            objeto(fuente(Fuente.NORMAL));
            objeto(fuente(Fuente.NEGRITA));
            for (int i = 0; i < paginas.size(); i++) {
                objeto("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + numero(ANCHO_PAGINA) + ' '
                    + numero(ALTO_PAGINA) + "] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents "
                    + (primeraPagina + 2 * i + 1) + " 0 R >>");
                byte[] flujo = paginas.get(i).getBytes(StandardCharsets.US_ASCII);
                objeto("<< /Length " + flujo.length + " >>\nstream\n" + paginas.get(i) + "\nendstream");
            }
            int informacion = posiciones.size() + 1;
            objeto("<< /Title (" + Maquetador.cadena(codificar(titulo)) + ") /Producer (pasantias-fq) >>");

            int inicioXref = salida.size();
            StringBuilder xref = new StringBuilder("xref\n0 " + (posiciones.size() + 1) + "\n0000000000 65535 f \n");
            for (int posicion : posiciones) {
                xref.append(String.format(Locale.ROOT, "%010d 00000 n \n", posicion));
            }
            ascii(xref.toString());
            ascii("trailer\n<< /Size " + (posiciones.size() + 1) + " /Root 1 0 R /Info " + informacion
                + " 0 R >>\nstartxref\n" + inicioXref + "\n%%EOF\n");
            return salida.toByteArray();
        }

        private static String fuente(Fuente fuente) {
            return "<< /Type /Font /Subtype /Type1 /BaseFont /" + fuente.nombreBase()
                + " /Encoding /WinAnsiEncoding >>";
        }

        private void objeto(String cuerpo) {
            posiciones.add(salida.size());
            ascii(posiciones.size() + " 0 obj\n" + cuerpo + "\nendobj\n");
        }

        /** El comentario binario de la cabecera es Latin-1; todo lo demás es ASCII. */
        private void ascii(String texto) {
            salida.writeBytes(texto.getBytes(StandardCharsets.ISO_8859_1));
        }
    }

    private static String numero(double valor) {
        return String.format(Locale.ROOT, "%.2f", valor);
    }
}
