package ec.edu.uce.fq.pasantias.academico.web;

import ec.edu.uce.fq.pasantias.academico.PeriodoAcademico;
import ec.edu.uce.fq.pasantias.academico.PeriodosAcademicos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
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

/** Períodos académicos para el administrador (SPEC-013). */
@RestController
@RequestMapping("/api/admin/periodos")
public class PeriodosController {

    private final PeriodosAcademicos periodos;

    public PeriodosController(PeriodosAcademicos periodos) {
        this.periodos = periodos;
    }

    @GetMapping
    public ResponseEntity<List<PeriodoAcademico>> listar() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(periodos.listar());
    }

    @PostMapping
    public ResponseEntity<PeriodoAcademico> crear(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody NuevoPeriodo solicitud
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
            .body(periodos.crear(UUID.fromString(jwt.getSubject()), solicitud.nombre(), solicitud.fechaInicio(),
                solicitud.fechaFin()));
    }

    @PutMapping("/{id}/activo")
    public ResponseEntity<List<PeriodoAcademico>> cambiarActivo(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody EstadoPeriodo solicitud
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(periodos.cambiarActivo(UUID.fromString(jwt.getSubject()), id, solicitud.activo()));
    }

    public record NuevoPeriodo(
        @NotBlank @Size(max = 60) String nombre,
        @NotNull LocalDate fechaInicio,
        @NotNull LocalDate fechaFin
    ) {
        @AssertTrue(message = "La fecha de fin debe ser posterior a la de inicio.")
        public boolean isFechasEnOrden() {
            return fechaInicio == null || fechaFin == null || fechaFin.isAfter(fechaInicio);
        }
    }

    public record EstadoPeriodo(@NotNull Boolean activo) {}
}
