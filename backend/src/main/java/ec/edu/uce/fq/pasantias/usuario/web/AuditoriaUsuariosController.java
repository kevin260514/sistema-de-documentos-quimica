package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuditoriaUsuariosController {

    private final AuditoriaUsuarios auditoria;

    public AuditoriaUsuariosController(AuditoriaUsuarios auditoria) {
        this.auditoria = auditoria;
    }

    @GetMapping("/api/admin/auditoria/usuarios/rechazos")
    public ResponseEntity<AuditoriaUsuarios.Pagina> listarRechazos(
        @RequestParam(name = "page", defaultValue = "0") @Min(0) @Max(1_000_000) int pagina,
        @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int tamano
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(auditoria.listarRechazos(pagina, tamano));
    }

    @GetMapping("/api/admin/usuarios/{id}/auditoria")
    public ResponseEntity<AuditoriaUsuarios.Pagina> listar(
        @PathVariable("id") UUID id,
        @RequestParam(name = "page", defaultValue = "0") @Min(0) @Max(1_000_000) int pagina,
        @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int tamano
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(auditoria.listar(id, pagina, tamano));
    }
}
