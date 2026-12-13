package ec.edu.uce.fq.pasantias.revision.web;

import ec.edu.uce.fq.pasantias.academico.PeriodoAcademico;
import ec.edu.uce.fq.pasantias.academico.PeriodosAcademicos;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.revision.ConsultaTramites;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Búsqueda de trámites enviados en cualquier estado y períodos para filtrarla (SPEC-019). */
@RestController
@RequestMapping("/api/secretaria")
public class TramitesSecretariaController {

    private final ConsultaTramites tramites;
    private final PeriodosAcademicos periodos;

    public TramitesSecretariaController(ConsultaTramites tramites, PeriodosAcademicos periodos) {
        this.tramites = tramites;
        this.periodos = periodos;
    }

    @GetMapping("/tramites")
    public ResponseEntity<ConsultaTramites.Pagina> buscar(
        @RequestParam(required = false) @Size(max = 100) String texto,
        @RequestParam(required = false) EstadoPasantia estado,
        @RequestParam(required = false) UUID periodo,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(tramites.buscar(new ConsultaTramites.Filtro(texto, estado, periodo), page, size));
    }

    @GetMapping("/periodos")
    public ResponseEntity<List<PeriodoAcademico>> periodos() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(periodos.listar());
    }
}
