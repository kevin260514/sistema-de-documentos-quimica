package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;
import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios.Operacion;
import ec.edu.uce.fq.pasantias.usuario.GestionOperativaUsuarios;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/usuarios/{id}")
public class GestionOperativaUsuariosController {

    private final GestionOperativaUsuarios gestion;

    public GestionOperativaUsuariosController(GestionOperativaUsuarios gestion) {
        this.gestion = gestion;
    }

    @PutMapping("/estado")
    @AuditarRechazo(Operacion.CAMBIO_ESTADO)
    public ResponseEntity<Void> cambiarEstado(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id, @Valid @RequestBody CambioEstado cambio
    ) {
        return responder(gestion.cambiarEstado(UUID.fromString(jwt.getSubject()), id, cambio.activo()));
    }

    @PutMapping("/roles")
    @AuditarRechazo(Operacion.CAMBIO_ROLES)
    public ResponseEntity<Void> cambiarRoles(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id, @Valid @RequestBody CambioRoles cambio
    ) {
        return responder(gestion.cambiarRoles(UUID.fromString(jwt.getSubject()), id, cambio.roles()));
    }

    @PutMapping("/contrasena-temporal")
    @AuditarRechazo(Operacion.RESTABLECIMIENTO_CONTRASENA)
    public ResponseEntity<Void> restablecerPassword(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id, @Valid @RequestBody CambioPassword cambio
    ) {
        try {
            return responder(gestion.restablecerPassword(UUID.fromString(jwt.getSubject()),
                id, cambio.passwordTemporal()));
        } catch (InvalidPasswordException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "La contraseña temporal debe cumplir la política y ser diferente de la actual.");
        }
    }

    private ResponseEntity<Void> responder(GestionOperativaUsuarios.Resultado resultado) {
        return switch (resultado) {
            case ACTUALIZADO -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
            case NO_ENCONTRADO -> ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
            case CUENTA_PROTEGIDA -> throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "No se puede realizar esta operación sobre una cuenta administradora.");
            case ROLES_INVALIDOS -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Selecciona al menos un rol operativo.");
        };
    }

    public record CambioEstado(@NotNull Boolean activo) {}

    public record CambioRoles(@NotEmpty @Size(max = 3) Set<@NotNull Rol> roles) {}

    public record CambioPassword(@NotBlank @Size(max = 256) String passwordTemporal) {
        @Override
        public String toString() {
            return "CambioPassword[REDACTED]";
        }
    }
}
