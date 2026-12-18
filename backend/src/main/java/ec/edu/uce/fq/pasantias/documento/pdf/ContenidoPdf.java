package ec.edu.uce.fq.pasantias.documento.pdf;

import java.util.List;

/**
 * Documento formal de una o más páginas A4:
 * <ul>
 *   <li>{@code emblema}: escudo del membrete, a la izquierda del encabezado; null para un membrete solo de texto.</li>
 *   <li>{@code encabezado}: líneas del membrete (institución, dependencia), sobre un filete dorado.</li>
 *   <li>{@code titulares}: título del documento, centrado; la primera línea destaca y las demás la complementan.</li>
 *   <li>{@code parrafos}: cuerpo justificado.</li>
 *   <li>{@code cierre}: líneas centradas tras un espacio para firmar a mano; una línea solo de guiones bajos se dibuja
 *   como la raya de la firma.</li>
 * </ul>
 * El {@code titulo} va en las propiedades del PDF y en el pie de cada página.
 */
public record ContenidoPdf(String titulo, ImagenJpeg emblema, List<String> encabezado, List<String> titulares,
                           List<String> parrafos, List<String> cierre) {

    public ContenidoPdf {
        encabezado = List.copyOf(encabezado);
        titulares = List.copyOf(titulares);
        parrafos = List.copyOf(parrafos);
        cierre = List.copyOf(cierre);
    }
}
