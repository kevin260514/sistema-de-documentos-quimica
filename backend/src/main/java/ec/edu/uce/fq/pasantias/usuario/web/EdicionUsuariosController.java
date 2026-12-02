package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.usuario.EdicionUsuarios;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class EdicionUsuariosController {

    private final EdicionUsuarios edicion;

    public EdicionUsuariosController(EdicionUsuarios edicion) {
        this.edicion = edicion;
    }

    @PutMapping("/api/admin/usuarios/{id}/datos-personales")
    public ResponseEntity<Void> editar(
        @PathVariable("id") UUID id,
        @Valid @RequestBody DatosPersonales datos
    ) {
        try {
            boolean actualizado = edicion.editar(id, datos.nombres(), datos.apellidos(), datos.correo());
            return ResponseEntity.status(actualizado ? HttpStatus.NO_CONTENT : HttpStatus.NOT_FOUND)
                .cacheControl(CacheControl.noStore()).build();
        } catch (DataIntegrityViolationException error) {
            for (Throwable causa = error.getCause(); causa != null; causa = causa.getCause()) {
                if (causa instanceof ConstraintViolationException violacion
                    && "ux_usuario_correo".equals(violacion.getConstraintName())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "El correo ya está asignado a otra cuenta.");
                }
            }
            throw error;
        }
    }

    public record DatosPersonales(
        @NotBlank @Size(max = 100) String nombres,
        @NotBlank @Size(max = 100) String apellidos,
        @NotBlank @Email @Size(max = 150) String correo
    ) {}
}
