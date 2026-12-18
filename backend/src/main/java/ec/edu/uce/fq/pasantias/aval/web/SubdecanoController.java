package ec.edu.uce.fq.pasantias.aval.web;

import ec.edu.uce.fq.pasantias.aval.BandejaAvales;
import ec.edu.uce.fq.pasantias.aval.ConsultaAvales;
import ec.edu.uce.fq.pasantias.aval.ResolverAval;
import ec.edu.uce.fq.pasantias.common.SolicitudConMotivo;
import ec.edu.uce.fq.pasantias.documento.ConsultaDocumentos;
import ec.edu.uce.fq.pasantias.documento.web.RespuestaPdf;
import ec.edu.uce.fq.pasantias.domain.workflow.EstadoAval;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import ec.edu.uce.fq.pasantias.revision.ConsultaExpediente;
import ec.edu.uce.fq.pasantias.revision.Expediente;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Firma del aval por el Subdecanato (SPEC-016). Solo ve los trámites que ya tienen algún aval: el resto del
 * expediente no le corresponde.
 */
@RestController
@RequestMapping("/api/subdecano")
public class SubdecanoController {

    private final BandejaAvales bandeja;
    private final ConsultaAvales avales;
    private final ConsultaExpediente expedientes;
    private final ConsultaDocumentos documentos;
    private final ResolverAval resolverAval;
    private final RespuestaPdf respuestaPdf;

    public SubdecanoController(BandejaAvales bandeja, ConsultaAvales avales, ConsultaExpediente expedientes,
                               ConsultaDocumentos documentos, ResolverAval resolverAval, RespuestaPdf respuestaPdf) {
        this.bandeja = bandeja;
        this.avales = avales;
        this.expedientes = expedientes;
        this.documentos = documentos;
        this.resolverAval = resolverAval;
        this.respuestaPdf = respuestaPdf;
    }

    /** Sin {@code estado} lista todos: primero los pendientes de firma (SPEC-022). */
    @GetMapping("/avales")
    public ResponseEntity<BandejaAvales.Pagina> avales(
        @RequestParam(required = false) @Size(max = 100) String texto,
        @RequestParam(required = false) EstadoAval estado,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size
    ) {
        return sinCache(bandeja.buscar(new BandejaAvales.Filtro(texto, estado), page, size));
    }

    @GetMapping("/tramites/{id}")
    public ResponseEntity<Expediente> expediente(@PathVariable("id") UUID id) {
        exigirAval(id);
        return sinCache(expedientes.buscar(id));
    }

    @GetMapping("/tramites/{id}/documentos/{documento}/archivo")
    public ResponseEntity<Resource> descargarDocumento(@PathVariable("id") UUID id,
                                                       @PathVariable("documento") UUID documento) {
        exigirAval(id);
        return respuestaPdf.de(documentos.archivoDeTramiteEnviado(id, documento));
    }

    @GetMapping("/tramites/{id}/avales/{aval}/archivo")
    public ResponseEntity<Resource> descargarAval(@PathVariable("id") UUID id, @PathVariable("aval") UUID aval) {
        return respuestaPdf.de(avales.archivo(id, aval));
    }

    @PostMapping("/tramites/{id}/aval/firma")
    public ResponseEntity<Expediente> firmar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @RequestParam("version") @PositiveOrZero long version,
        @RequestParam("archivo") MultipartFile archivo
    ) throws IOException {
        try (InputStream escaneo = archivo.getInputStream()) {
            resolverAval.firmar(usuario(jwt), id, version, archivo.getSize(), escaneo);
        }
        return sinCache(expedientes.buscar(id));
    }

    @PostMapping("/tramites/{id}/aval/rechazo")
    public ResponseEntity<Expediente> rechazar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody SolicitudConMotivo rechazo
    ) {
        resolverAval.rechazar(usuario(jwt), id, rechazo.version(), rechazo.motivo());
        return sinCache(expedientes.buscar(id));
    }

    private void exigirAval(UUID tramite) {
        if (!avales.tieneAvales(tramite)) {
            throw new TramiteNoEncontradoException();
        }
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static <T> ResponseEntity<T> sinCache(T cuerpo) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cuerpo);
    }
}
