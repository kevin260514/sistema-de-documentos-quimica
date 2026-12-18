package ec.edu.uce.fq.pasantias.revision.web;

import ec.edu.uce.fq.pasantias.aval.ConsultaAvales;
import ec.edu.uce.fq.pasantias.aval.GenerarAval;
import ec.edu.uce.fq.pasantias.aval.ResolverAval;
import ec.edu.uce.fq.pasantias.common.SolicitudConMotivo;
import ec.edu.uce.fq.pasantias.documento.ConsultaDocumentos;
import ec.edu.uce.fq.pasantias.documento.web.RespuestaPdf;
import ec.edu.uce.fq.pasantias.pasantia.CancelarTramite;
import ec.edu.uce.fq.pasantias.revision.BandejaSolicitudes;
import ec.edu.uce.fq.pasantias.revision.ConsultaExpediente;
import ec.edu.uce.fq.pasantias.revision.DecisionRevision;
import ec.edu.uce.fq.pasantias.revision.Expediente;
import ec.edu.uce.fq.pasantias.revision.RevisarSolicitud;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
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

/**
 * Bandeja, revisión de solicitudes y evidencias, generación y anulación del aval, y cancelación de trámites por
 * Secretaría (SPEC-012, 015, 016 y 018).
 */
@RestController
@RequestMapping("/api/secretaria/solicitudes")
public class RevisionSecretariaController {

    private final BandejaSolicitudes bandeja;
    private final ConsultaExpediente expedientes;
    private final ConsultaDocumentos documentos;
    private final RevisarSolicitud revisarSolicitud;
    private final GenerarAval generarAval;
    private final ResolverAval resolverAval;
    private final CancelarTramite cancelarTramite;
    private final ConsultaAvales avales;
    private final RespuestaPdf respuestaPdf;

    public RevisionSecretariaController(BandejaSolicitudes bandeja, ConsultaExpediente expedientes,
                                        ConsultaDocumentos documentos, RevisarSolicitud revisarSolicitud,
                                        GenerarAval generarAval, ResolverAval resolverAval,
                                        CancelarTramite cancelarTramite, ConsultaAvales avales,
                                        RespuestaPdf respuestaPdf) {
        this.bandeja = bandeja;
        this.expedientes = expedientes;
        this.documentos = documentos;
        this.revisarSolicitud = revisarSolicitud;
        this.generarAval = generarAval;
        this.resolverAval = resolverAval;
        this.cancelarTramite = cancelarTramite;
        this.avales = avales;
        this.respuestaPdf = respuestaPdf;
    }

    @GetMapping
    public ResponseEntity<BandejaSolicitudes.Pagina> pendientes(
        @RequestParam(required = false) BandejaSolicitudes.Tarea tarea,
        @RequestParam(required = false) @Size(max = 100) String texto,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size
    ) {
        return sinCache(bandeja.pendientes(new BandejaSolicitudes.Filtro(tarea, texto), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Expediente> expediente(@PathVariable("id") UUID id) {
        return sinCache(expedientes.buscar(id));
    }

    @GetMapping("/{id}/documentos/{documento}/archivo")
    public ResponseEntity<Resource> descargar(@PathVariable("id") UUID id, @PathVariable("documento") UUID documento) {
        return respuestaPdf.de(documentos.archivoDeTramiteEnviado(id, documento));
    }

    @GetMapping("/{id}/avales/{aval}/archivo")
    public ResponseEntity<Resource> descargarAval(@PathVariable("id") UUID id, @PathVariable("aval") UUID aval) {
        return respuestaPdf.de(avales.archivo(id, aval));
    }

    @PostMapping("/{id}/aval")
    public ResponseEntity<Expediente> generarAval(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody GeneracionAval solicitud
    ) {
        generarAval.ejecutar(UUID.fromString(jwt.getSubject()), id, solicitud.version());
        return sinCache(expedientes.buscar(id));
    }

    @PostMapping("/{id}/aval/anulacion")
    public ResponseEntity<Expediente> anularAval(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody SolicitudConMotivo anulacion
    ) {
        resolverAval.anular(UUID.fromString(jwt.getSubject()), id, anulacion.version(), anulacion.motivo());
        return sinCache(expedientes.buscar(id));
    }

    @PostMapping("/{id}/cancelacion")
    public ResponseEntity<Expediente> cancelar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody SolicitudConMotivo cancelacion
    ) {
        cancelarTramite.porSecretaria(UUID.fromString(jwt.getSubject()), id, cancelacion.version(),
            cancelacion.motivo());
        return sinCache(expedientes.buscar(id));
    }

    @PostMapping("/{id}/revision")
    public ResponseEntity<Expediente> revisar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody RevisionSolicitud solicitud
    ) {
        return sinCache(revisarSolicitud.ejecutar(UUID.fromString(jwt.getSubject()), id, solicitud.version(),
            solicitud.decision(), solicitud.comentario()));
    }

    private static <T> ResponseEntity<T> sinCache(T cuerpo) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cuerpo);
    }

    public record GeneracionAval(@NotNull @PositiveOrZero Long version) {}

    public record RevisionSolicitud(
        @NotNull @PositiveOrZero Long version,
        @NotNull DecisionRevision decision,
        @Size(max = 2000) String comentario
    ) {
        @AssertTrue(message = "Para observar la solicitud escribe un comentario.")
        public boolean isComentarioPresenteSiObserva() {
            return decision == null || !decision.exigeComentario() || (comentario != null && !comentario.isBlank());
        }
    }
}
