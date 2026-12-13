package ec.edu.uce.fq.pasantias.pasantia;

import static ec.edu.uce.fq.pasantias.pasantia.Textos.normalizar;

/** Datos de la entidad receptora tal como los registra el estudiante (SPEC-009). Su RUC o cédula la identifica. */
public record EntidadReceptora(
    String identificacion,
    String nombre,
    String direccion,
    String contactoNombre,
    String contactoCorreo,
    String contactoTelefono
) {
    public EntidadReceptora {
        identificacion = normalizar(identificacion);
        nombre = normalizar(nombre);
        direccion = normalizar(direccion);
        contactoNombre = normalizar(contactoNombre);
        contactoCorreo = normalizar(contactoCorreo);
        contactoTelefono = normalizar(contactoTelefono);
    }
}
