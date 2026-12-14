package ec.edu.uce.fq.pasantias.academico.web;

import ec.edu.uce.fq.pasantias.academico.Carrera;
import ec.edu.uce.fq.pasantias.academico.CatalogoCarreras;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Carreras de la facultad para el administrador (SPEC-013). */
@RestController
@RequestMapping("/api/admin/carreras")
public class CarrerasController {

    private final CatalogoCarreras carreras;

    public CarrerasController(CatalogoCarreras carreras) {
        this.carreras = carreras;
    }

    @GetMapping
    public ResponseEntity<List<Carrera>> listar() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(carreras.listar());
    }

    @PostMapping
    public ResponseEntity<Carrera> crear(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody NombreCarrera solicitud
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
            .body(carreras.crear(UUID.fromString(jwt.getSubject()), solicitud.nombre()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Carrera> renombrar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody NombreCarrera solicitud
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(carreras.renombrar(UUID.fromString(jwt.getSubject()), id, solicitud.nombre()));
    }

    public record NombreCarrera(@NotBlank @Size(max = 150) String nombre) {}
}
