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
 * Escribe un {@link ContenidoPdf} como PDF 1.4 en A4 con las fuentes estándar Helvetica, sin dependencias externas:
 * membrete con el escudo y un filete dorado, título centrado, cuerpo justificado, espacio para la firma y un pie con
 * el título y el número de página. El texto se codifica en Windows-1252 (WinAnsiEncoding), que cubre el español;
 * otros caracteres se sustituyen por "?". La salida es determinista: el mismo contenido produce los mismos bytes.
 */
public final class PdfDeTexto {

    private static final double ANCHO_PAGINA = 595.28;
    private static final double ALTO_PAGINA = 841.89;
    private static final double MARGEN = 72;
    private static final double MARGEN_SUPERIOR = 54;
    private static final double ANCHO_UTIL = ANCHO_PAGINA - 2 * MARGEN;

    private static final double LADO_EMBLEMA = 68;
    private static final double SEPARACION_EMBLEMA = 14;
    private static final double TAMANO_INSTITUCION = 12.5;
    private static final double TAMANO_DEPENDENCIA = 10.5;
    private static final double TAMANO_TITULO = 16;
    private static final double TAMANO_SUBTITULO = 11.5;
    private static final double TAMANO_TEXTO = 11;
    private static final double TAMANO_CIERRE = 10.5;
    private static final double TAMANO_PIE = 8.5;
    private static final double INTERLINEA_TEXTO = 17;
    private static final double SEPARACION_PARRAFOS = 9;
    private static final double ESPACIO_PARA_FIRMA = 60;
    private static final double ANCHO_FIRMA = 190;
    private static final double ALTO_PIE = 44;

    // Colores de la Facultad: violeta del escudo para los títulos, oro del aro para los filetes.
    private static final String VIOLETA = "0.149 0.141 0.353";
    private static final String GRIS = "0.302 0.314 0.447";
    private static final String TINTA = "0.086 0.090 0.184";
    private static final String ORO = "0.812 0.682 0.004";

    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private PdfDeTexto() {}

    public static byte[] generar(ContenidoPdf contenido) {
        Maquetador maquetador = new Maquetador();
        maquetador.membrete(contenido.emblema(), contenido.encabezado());
        for (int i = 0; i < contenido.titulares().size(); i++) {
            boolean principal = i == 0;
            maquetador.lineaCentrada(contenido.titulares().get(i), principal ? Fuente.NEGRITA : Fuente.NORMAL,
                principal ? TAMANO_TITULO : TAMANO_SUBTITULO, principal ? 22 : 17, principal ? VIOLETA : GRIS);
        }
        maquetador.espacio(24);
        for (String parrafo : contenido.parrafos()) {
            List<byte[]> lineas = ajustar(codificar(parrafo), Fuente.NORMAL, TAMANO_TEXTO);
            for (int i = 0; i < lineas.size(); i++) {
                maquetador.lineaDelCuerpo(lineas.get(i), i < lineas.size() - 1);
            }
            maquetador.espacio(SEPARACION_PARRAFOS);
        }
        maquetador.mantenerJuntas(ESPACIO_PARA_FIRMA + contenido.cierre().size() * 15);
        maquetador.espacio(ESPACIO_PARA_FIRMA);
        for (String linea : contenido.cierre()) {
            if (linea.matches("_+")) {
                maquetador.rayaDeFirma();
            } else {
                maquetador.lineaCentrada(linea, Fuente.NORMAL, TAMANO_CIERRE, 15, TINTA);
            }
        }
        List<String> paginas = maquetador.paginas();
        List<String> conPie = new ArrayList<>(paginas.size());
        for (int i = 0; i < paginas.size(); i++) {
            conPie.add(paginas.get(i) + pie(contenido.titulo(), i + 1, paginas.size()));
        }
        return new Escritor().escribir(contenido.titulo(), contenido.emblema(), conPie);
    }

    /** Filete dorado fino con el título a la izquierda y "Página n de N" a la derecha. */
    private static String pie(String titulo, int pagina, int total) {
        byte[] numero = codificar("Página " + pagina + " de " + total);
        double xNumero = ANCHO_PAGINA - MARGEN - Fuente.NORMAL.ancho(numero, TAMANO_PIE);
        return raya(MARGEN, ANCHO_PAGINA - MARGEN, ALTO_PIE + 13, 0.6, ORO)
            + texto(codificar(titulo), Fuente.NORMAL, TAMANO_PIE, MARGEN, ALTO_PIE, GRIS, 0)
            + texto(numero, Fuente.NORMAL, TAMANO_PIE, xNumero, ALTO_PIE, GRIS, 0);
    }

    private static String texto(byte[] texto, Fuente fuente, double tamano, double x, double y, String color,
                                double espaciado) {
        return "BT " + color + " rg /" + fuente.recurso() + ' ' + numero(tamano) + " Tf " + numero(espaciado) + " Tw "
            + numero(x) + ' ' + numero(y) + " Td (" + cadena(texto) + ") Tj ET\n";
    }

    private static String raya(double desde, double hasta, double y, double grosor, String color) {
        return color + " RG " + numero(grosor) + " w " + numero(desde) + ' ' + numero(y) + " m " + numero(hasta) + ' '
            + numero(y) + " l S\n";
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
        return ajustar(texto, fuente, tamano, ANCHO_UTIL);
    }

    private static List<byte[]> ajustar(byte[] texto, Fuente fuente, double tamano, double ancho) {
        List<byte[]> lineas = new ArrayList<>();
        ByteArrayOutputStream actual = new ByteArrayOutputStream();
        for (byte[] palabra : palabras(texto)) {
            byte[] candidata = actual.size() == 0 ? palabra : unir(actual.toByteArray(), palabra);
            if (fuente.ancho(candidata, tamano) <= ancho) {
                actual.reset();
                actual.writeBytes(candidata);
                continue;
            }
            if (actual.size() > 0) {
                lineas.add(actual.toByteArray());
                actual.reset();
            }
            byte[] resto = palabra;
            while (fuente.ancho(resto, tamano) > ancho) {
                int corte = caben(resto, fuente, tamano, ancho);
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

    private static int caben(byte[] texto, Fuente fuente, double tamano, double ancho) {
        int cantidad = 1;
        while (cantidad < texto.length
            && fuente.ancho(Arrays.copyOf(texto, cantidad + 1), tamano) <= ancho) {
            cantidad++;
        }
        return cantidad;
    }

    /** Coloca el contenido de arriba abajo y abre una página nueva cuando la actual se llena. */
    private static final class Maquetador {

        private final List<StringBuilder> paginas = new ArrayList<>();
        private StringBuilder pagina;
        private double y;

        Maquetador() {
            nuevaPagina();
        }

        /**
         * Escudo a la izquierda y, centradas en su alto, la institución en negrita y las dependencias debajo; sin
         * escudo, todo centrado. Cierra con el filete dorado a todo el ancho.
         */
        void membrete(ImagenJpeg emblema, List<String> lineas) {
            if (emblema == null) {
                for (int i = 0; i < lineas.size(); i++) {
                    lineaCentrada(lineas.get(i), i == 0 ? Fuente.NEGRITA : Fuente.NORMAL,
                        i == 0 ? TAMANO_INSTITUCION : TAMANO_DEPENDENCIA, i == 0 ? 17 : 14, i == 0 ? VIOLETA : GRIS);
                }
            } else {
                double arriba = y;
                pagina.append("q ").append(numero(LADO_EMBLEMA)).append(" 0 0 ").append(numero(LADO_EMBLEMA)).append(' ')
                    .append(numero(MARGEN)).append(' ').append(numero(arriba - LADO_EMBLEMA)).append(" cm /Im1 Do Q\n");
                double x = MARGEN + LADO_EMBLEMA + SEPARACION_EMBLEMA;
                double ancho = ANCHO_PAGINA - MARGEN - x;
                List<Renglon> renglones = new ArrayList<>();
                for (int i = 0; i < lineas.size(); i++) {
                    Fuente fuente = i == 0 ? Fuente.NEGRITA : Fuente.NORMAL;
                    double tamano = i == 0 ? TAMANO_INSTITUCION : TAMANO_DEPENDENCIA;
                    for (byte[] linea : ajustar(codificar(lineas.get(i)), fuente, tamano, ancho)) {
                        renglones.add(new Renglon(linea, fuente, tamano, i == 0 ? 17 : 14, i == 0 ? VIOLETA : GRIS));
                    }
                }
                double alto = renglones.stream().mapToDouble(Renglon::interlinea).sum();
                y = arriba - Math.max(0, (LADO_EMBLEMA - alto) / 2) + 3;
                for (Renglon renglon : renglones) {
                    y -= renglon.interlinea();
                    pagina.append(texto(renglon.texto(), renglon.fuente(), renglon.tamano(), x, y, renglon.color(), 0));
                }
                y = Math.min(y, arriba - LADO_EMBLEMA);
            }
            y -= 12;
            pagina.append(raya(MARGEN, ANCHO_PAGINA - MARGEN, y, 1.6, ORO));
            y -= 30;
        }

        void lineaCentrada(String texto, Fuente fuente, double tamano, double interlinea, String color) {
            for (byte[] linea : ajustar(codificar(texto), fuente, tamano)) {
                double x = MARGEN + (ANCHO_UTIL - fuente.ancho(linea, tamano)) / 2;
                linea(linea, fuente, tamano, x, interlinea, color, 0);
            }
        }

        /** Las líneas que no cierran el párrafo se justifican repartiendo el sobrante entre los espacios. */
        void lineaDelCuerpo(byte[] texto, boolean justificar) {
            long espacios = 0;
            for (byte caracter : texto) {
                espacios += caracter == ' ' ? 1 : 0;
            }
            double sobrante = ANCHO_UTIL - Fuente.NORMAL.ancho(texto, TAMANO_TEXTO);
            double espaciado = justificar && espacios > 0 ? sobrante / espacios : 0;
            linea(texto, Fuente.NORMAL, TAMANO_TEXTO, MARGEN, INTERLINEA_TEXTO, TINTA, espaciado);
        }

        /** La raya donde se firma, centrada; la línea siguiente queda justo debajo. */
        void rayaDeFirma() {
            double x = MARGEN + (ANCHO_UTIL - ANCHO_FIRMA) / 2;
            pagina.append(raya(x, x + ANCHO_FIRMA, y, 0.8, TINTA));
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

        private void linea(byte[] texto, Fuente fuente, double tamano, double x, double interlinea, String color,
                           double espaciado) {
            if (y - interlinea < MARGEN) {
                nuevaPagina();
            }
            y -= interlinea;
            pagina.append(texto(texto, fuente, tamano, x, y, color, espaciado));
        }

        private void nuevaPagina() {
            pagina = new StringBuilder();
            paginas.add(pagina);
            y = ALTO_PAGINA - MARGEN_SUPERIOR;
        }

        private record Renglon(byte[] texto, Fuente fuente, double tamano, double interlinea, String color) {}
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

    /** Serializa objetos, tabla xref y trailer, llevando la posición de cada objeto. */
    private static final class Escritor {

        private final ByteArrayOutputStream salida = new ByteArrayOutputStream();
        private final List<Integer> posiciones = new ArrayList<>();

        byte[] escribir(String titulo, ImagenJpeg emblema, List<String> paginas) {
            ascii("%PDF-1.4\n%âãÏÓ\n");
            int primeraPagina = emblema == null ? 5 : 6;
            StringBuilder hijos = new StringBuilder();
            for (int i = 0; i < paginas.size(); i++) {
                hijos.append(primeraPagina + 2 * i).append(" 0 R ");
            }
            objeto("<< /Type /Catalog /Pages 2 0 R >>");
            objeto("<< /Type /Pages /Kids [" + hijos.toString().strip() + "] /Count " + paginas.size() + " >>");
            objeto(fuente(Fuente.NORMAL));
            objeto(fuente(Fuente.NEGRITA));
            String imagenes = "";
            if (emblema != null) {
                imagen(emblema);
                imagenes = " /XObject << /Im1 5 0 R >>";
            }
            for (int i = 0; i < paginas.size(); i++) {
                objeto("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + numero(ANCHO_PAGINA) + ' '
                    + numero(ALTO_PAGINA) + "] /Resources << /Font << /F1 3 0 R /F2 4 0 R >>" + imagenes
                    + " >> /Contents " + (primeraPagina + 2 * i + 1) + " 0 R >>");
                byte[] flujo = paginas.get(i).getBytes(StandardCharsets.US_ASCII);
                objeto("<< /Length " + flujo.length + " >>\nstream\n" + paginas.get(i) + "\nendstream");
            }
            int informacion = posiciones.size() + 1;
            objeto("<< /Title (" + cadena(codificar(titulo)) + ") /Producer (pasantias-fq) >>");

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

        /** El JPEG va sin tocar: el lector lo decodifica con DCTDecode. */
        private void imagen(ImagenJpeg imagen) {
            posiciones.add(salida.size());
            ascii(posiciones.size() + " 0 obj\n<< /Type /XObject /Subtype /Image /Width " + imagen.ancho()
                + " /Height " + imagen.alto() + " /ColorSpace " + imagen.espacioDeColor()
                + " /BitsPerComponent 8 /Filter /DCTDecode /Length " + imagen.datos().length + " >>\nstream\n");
            salida.writeBytes(imagen.datos());
            ascii("\nendstream\nendobj\n");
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
