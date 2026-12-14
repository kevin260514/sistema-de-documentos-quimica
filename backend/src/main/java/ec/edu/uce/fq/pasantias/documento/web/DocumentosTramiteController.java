package ec.edu.uce.fq.pasantias.documento.web;

import ec.edu.uce.fq.pasantias.documento.CargaDocumentos;
import ec.edu.uce.fq.pasantias.documento.ConsultaDocumentos;
import ec.edu.uce.fq.pasantias.documento.DocumentoSubido;
import ec.edu.uce.fq.pasantias.documento.Requisito;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Documentos de cada etapa del trámite propio (SPEC-010, SPEC-015). */
@RestController
public class DocumentosTramiteController {

    private static final String BASE = "/api/pasantias/mias/{tramite}/documentos";

    private final ConsultaDocumentos consulta;
    private final CargaDocumentos carga;
    private final RespuestaPdf respuestaPdf;

    public DocumentosTramiteController(ConsultaDocumentos consulta, CargaDocumentos carga, RespuestaPdf respuestaPdf) {
        this.consulta = consulta;
        this.carga = carga;
        this.respuestaPdf = respuestaPdf;
    }

    @GetMapping(BASE)
    public ResponseEntity<List<Requisito>> requisitos(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("tramite") UUID tramite,
        @RequestParam(name = "etapa", defaultValue = "SOLICITUD") Etapa etapa
    ) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(consulta.requisitos(usuario(jwt), tramite, etapa));
    }

    @PostMapping(BASE + "/{tipo}")
    public ResponseEntity<DocumentoSubido> subir(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("tramite") UUID tramite,
        @PathVariable("tipo") String tipo,
        @RequestParam("archivo") MultipartFile archivo
    ) throws IOException {
        try (InputStream contenido = archivo.getInputStream()) {
            DocumentoSubido documento = carga.subir(usuario(jwt), tramite, tipo, archivo.getOriginalFilename(),
                archivo.getSize(), contenido);
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(documento);
        }
    }

    @GetMapping(BASE + "/{documento}/archivo")
    public ResponseEntity<Resource> descargar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("tramite") UUID tramite,
        @PathVariable("documento") UUID documento
    ) {
        return respuestaPdf.de(consulta.archivo(usuario(jwt), tramite, documento));
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
