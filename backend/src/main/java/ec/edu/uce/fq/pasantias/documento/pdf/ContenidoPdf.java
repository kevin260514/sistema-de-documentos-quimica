package ec.edu.uce.fq.pasantias.documento.pdf;

import java.util.List;

/**
 * Documento formal de texto: un encabezado centrado en negrita, párrafos que se ajustan al ancho de la página y un
 * cierre centrado que deja antes un espacio para firmar a mano.
 */
public record ContenidoPdf(String titulo, List<String> encabezado, List<String> parrafos, List<String> cierre) {

    public ContenidoPdf {
        encabezado = List.copyOf(encabezado);
        parrafos = List.copyOf(parrafos);
        cierre = List.copyOf(cierre);
    }
}
