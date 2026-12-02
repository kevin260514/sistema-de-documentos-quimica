package ec.edu.uce.fq.pasantias.usuario.web;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class ConflictosUsuarios {

    private ConflictosUsuarios() {}

    static RuntimeException traducir(DataIntegrityViolationException error) {
        for (Throwable causa = error.getCause(); causa != null; causa = causa.getCause()) {
            if (causa instanceof ConstraintViolationException violacion) {
                String constraint = violacion.getConstraintName();
                if ("ux_usuario_correo".equals(constraint)) {
                    return new ResponseStatusException(HttpStatus.CONFLICT,
                        "El correo ya está asignado a otra cuenta.");
                }
                if ("usuario_cedula_key".equals(constraint)) {
                    return new ResponseStatusException(HttpStatus.CONFLICT,
                        "La cédula ya está asignada a otra cuenta.");
                }
            }
        }
        return error;
    }
}
