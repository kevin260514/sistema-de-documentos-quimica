package ec.edu.uce.fq.pasantias.aval.web;

import ec.edu.uce.fq.pasantias.aval.ConsultaAvales;
import ec.edu.uce.fq.pasantias.documento.web.RespuestaPdf;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** El estudiante descarga el aval firmado de su trámite terminado (SPEC-016). */
@RestController
public class AvalEstudianteController {

    private final ConsultaAvales avales;
    private final RespuestaPdf respuestaPdf;

    public AvalEstudianteController(ConsultaAvales avales, RespuestaPdf respuestaPdf) {
        this.avales = avales;
        this.respuestaPdf = respuestaPdf;
    }

    @GetMapping("/api/pasantias/mias/{id}/aval/archivo")
    public ResponseEntity<Resource> descargar(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return respuestaPdf.de(avales.archivoFirmado(UUID.fromString(jwt.getSubject()), id));
    }
}
