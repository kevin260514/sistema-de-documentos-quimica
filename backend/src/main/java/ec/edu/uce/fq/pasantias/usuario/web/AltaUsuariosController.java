package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;
import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios.Operacion;
import ec.edu.uce.fq.pasantias.usuario.AltaUsuarios;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AltaUsuariosController {

    private final AltaUsuarios alta;

    public AltaUsuariosController(AltaUsuarios alta) {
        this.alta = alta;
    }

    @PostMapping("/api/admin/usuarios")
    @AuditarRechazo(Operacion.ALTA_CUENTA)
    public ResponseEntity<CuentaCreada> crear(
        @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DatosAlta datos
    ) {
        if (datos.rol() == Rol.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol inicial no está permitido.");
        }
        try {
            UUID id = alta.crear(UUID.fromString(jwt.getSubject()), datos.cedula(), datos.nombres(), datos.apellidos(), datos.correo(),
                datos.rol(), datos.passwordTemporal());
            return ResponseEntity.created(URI.create("/api/admin/usuarios/" + id))
                .cacheControl(CacheControl.noStore()).body(new CuentaCreada(id));
        } catch (InvalidPasswordException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "La contraseña temporal no cumple la política.");
        } catch (DataIntegrityViolationException error) {
            throw ConflictosUsuarios.traducir(error);
        }
    }

    public record CuentaCreada(UUID id) {}

    public record DatosAlta(
        @NotBlank @Pattern(regexp = "[0-9]{10}") String cedula,
        @NotBlank @Size(max = 100) String nombres,
        @NotBlank @Size(max = 100) String apellidos,
        @NotBlank @Email @Size(max = 150) String correo,
        @NotNull Rol rol,
        @NotBlank @Size(max = 256) String passwordTemporal
    ) {
        @Override
        public String toString() {
            return "DatosAlta[REDACTED]";
        }
    }
}
