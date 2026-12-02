package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.usuario.GestionOperativaUsuarios;
import ec.edu.uce.fq.pasantias.usuario.Rol;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<Void> cambiarEstado(
        @PathVariable("id") UUID id, @Valid @RequestBody CambioEstado cambio
    ) {
        return responder(gestion.cambiarEstado(id, cambio.activo()));
    }

    @PutMapping("/roles")
    public ResponseEntity<Void> cambiarRoles(
        @PathVariable("id") UUID id, @Valid @RequestBody CambioRoles cambio
    ) {
        return responder(gestion.cambiarRoles(id, cambio.roles()));
    }

    private ResponseEntity<Void> responder(GestionOperativaUsuarios.Resultado resultado) {
        return switch (resultado) {
            case ACTUALIZADO -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
            case NO_ENCONTRADO -> ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
            case CUENTA_PROTEGIDA -> throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "No se puede cambiar el estado ni los roles de una cuenta administradora.");
            case ROLES_INVALIDOS -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Selecciona al menos un rol operativo.");
        };
    }

    public record CambioEstado(@NotNull Boolean activo) {}

    public record CambioRoles(@NotEmpty @Size(max = 3) Set<@NotNull Rol> roles) {}
}
