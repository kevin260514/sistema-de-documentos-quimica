package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.usuario.EdicionUsuarios;
import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios.Operacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EdicionUsuariosController {

    private final EdicionUsuarios edicion;

    public EdicionUsuariosController(EdicionUsuarios edicion) {
        this.edicion = edicion;
    }

    @PutMapping("/api/admin/usuarios/{id}/datos-personales")
    @AuditarRechazo(Operacion.EDICION_DATOS_PERSONALES)
    public ResponseEntity<Void> editar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody DatosPersonales datos
    ) {
        try {
            boolean actualizado = edicion.editar(UUID.fromString(jwt.getSubject()), id, datos.nombres(), datos.apellidos(), datos.correo());
            return ResponseEntity.status(actualizado ? HttpStatus.NO_CONTENT : HttpStatus.NOT_FOUND)
                .cacheControl(CacheControl.noStore()).build();
        } catch (DataIntegrityViolationException error) {
            throw ConflictosUsuarios.traducir(error);
        }
    }

    public record DatosPersonales(
        @NotBlank @Size(max = 100) String nombres,
        @NotBlank @Size(max = 100) String apellidos,
        @NotBlank @Email @Size(max = 150) String correo
    ) {}
}
