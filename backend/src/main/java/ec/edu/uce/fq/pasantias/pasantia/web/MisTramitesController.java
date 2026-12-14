package ec.edu.uce.fq.pasantias.pasantia.web;

import ec.edu.uce.fq.pasantias.pasantia.ConsultaMisTramites;
import ec.edu.uce.fq.pasantias.pasantia.CrearBorrador;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MisTramitesController {
    private final ConsultaMisTramites consulta;

    private final CrearBorrador crearBorrador;

    public MisTramitesController(ConsultaMisTramites consulta, CrearBorrador crearBorrador) {
        this.crearBorrador = crearBorrador;
        this.consulta = consulta;
    }

    @PostMapping("/api/pasantias/mias")
    public ResponseEntity<BorradorCreado> crear(@AuthenticationPrincipal Jwt jwt) {
        var id = crearBorrador.ejecutar(UUID.fromString(jwt.getSubject()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                "Necesitas una ficha de estudiante, un período activo y no tener otro trámite activo."));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
            .body(new BorradorCreado(id));
    }

    public record BorradorCreado(UUID id) {}

    @GetMapping("/api/pasantias/mias")
    public ResponseEntity<ConsultaMisTramites.Pagina> listar(
        @AuthenticationPrincipal Jwt jwt,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(consulta.listar(UUID.fromString(jwt.getSubject()), page, size));
    }
}
