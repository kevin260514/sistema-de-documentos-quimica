package ec.edu.uce.fq.pasantias.notificacion.web;

import ec.edu.uce.fq.pasantias.notificacion.AvisosDelUsuario;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Avisos propios de cualquier usuario autenticado (SPEC-017). */
@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionesController {

    private final AvisosDelUsuario avisos;

    public NotificacionesController(AvisosDelUsuario avisos) {
        this.avisos = avisos;
    }

    @GetMapping
    public ResponseEntity<AvisosDelUsuario.Pagina> listar(
        @AuthenticationPrincipal Jwt jwt,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(avisos.listar(usuario(jwt), page, size));
    }

    @PostMapping("/{id}/lectura")
    public ResponseEntity<Void> marcarLeido(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return avisos.marcarLeido(usuario(jwt), id)
            ? ResponseEntity.noContent().build()
            : ResponseEntity.notFound().build();
    }

    @PostMapping("/lectura")
    public ResponseEntity<Void> marcarTodosLeidos(@AuthenticationPrincipal Jwt jwt) {
        avisos.marcarTodosLeidos(usuario(jwt));
        return ResponseEntity.noContent().build();
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
