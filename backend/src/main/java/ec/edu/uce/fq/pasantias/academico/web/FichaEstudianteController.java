package ec.edu.uce.fq.pasantias.academico.web;

import ec.edu.uce.fq.pasantias.academico.FichaEstudiante;
import ec.edu.uce.fq.pasantias.academico.FichasEstudiante;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Ficha académica de una cuenta de estudiante, administrada desde su detalle (SPEC-013). */
@RestController
@RequestMapping("/api/admin/usuarios/{id}/ficha-estudiante")
public class FichaEstudianteController {

    private final FichasEstudiante fichas;

    public FichaEstudianteController(FichasEstudiante fichas) {
        this.fichas = fichas;
    }

    @GetMapping
    public ResponseEntity<RespuestaFicha> consultar(@PathVariable("id") UUID id) {
        return sinCache(new RespuestaFicha(fichas.consultar(id).orElse(null)));
    }

    @PutMapping
    public ResponseEntity<RespuestaFicha> guardar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody DatosFicha solicitud
    ) {
        return sinCache(new RespuestaFicha(
            fichas.guardar(UUID.fromString(jwt.getSubject()), id, solicitud.carreraId(), solicitud.nivel())));
    }

    private static ResponseEntity<RespuestaFicha> sinCache(RespuestaFicha respuesta) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(respuesta);
    }

    /** {@code ficha} es {@code null} cuando la cuenta todavía no tiene ficha. */
    public record RespuestaFicha(FichaEstudiante ficha) {}

    public record DatosFicha(@NotNull UUID carreraId, @NotNull @Min(1) @Max(12) Integer nivel) {}
}
