package ec.edu.uce.fq.pasantias.documento.web;

import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos;
import ec.edu.uce.fq.pasantias.documento.CargaDocumentos;
import ec.edu.uce.fq.pasantias.documento.ConsultaDocumentos;
import ec.edu.uce.fq.pasantias.documento.DocumentoSubido;
import ec.edu.uce.fq.pasantias.documento.Requisito;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Documentos de la solicitud del trámite propio (SPEC-010). */
@RestController
public class DocumentosTramiteController {

    private static final String BASE = "/api/pasantias/mias/{tramite}/documentos";

    private final ConsultaDocumentos consulta;
    private final CargaDocumentos carga;
    private final AlmacenDocumentos almacen;

    public DocumentosTramiteController(ConsultaDocumentos consulta, CargaDocumentos carga, AlmacenDocumentos almacen) {
        this.consulta = consulta;
        this.carga = carga;
        this.almacen = almacen;
    }

    @GetMapping(BASE)
    public ResponseEntity<List<Requisito>> requisitos(@AuthenticationPrincipal Jwt jwt,
                                                      @PathVariable("tramite") UUID tramite) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(consulta.requisitosDeSolicitud(usuario(jwt), tramite));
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
        var archivo = consulta.archivo(usuario(jwt), tramite, documento);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(archivo.nombreOriginal(), StandardCharsets.UTF_8).build().toString())
            .header("X-Content-Type-Options", "nosniff")
            .body(new FileSystemResource(almacen.ubicar(archivo.ruta())));
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
