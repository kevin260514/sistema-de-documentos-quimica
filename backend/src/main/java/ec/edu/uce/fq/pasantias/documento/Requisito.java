package ec.edu.uce.fq.pasantias.documento;

/** Tipo de documento pedido en la solicitud y su versión vigente, o {@code null} si aún no se subió. */
public record Requisito(String tipo, String nombre, boolean obligatorio, DocumentoSubido documento) {}
