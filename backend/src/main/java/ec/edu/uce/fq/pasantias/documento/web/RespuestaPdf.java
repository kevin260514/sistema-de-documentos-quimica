package ec.edu.uce.fq.pasantias.documento.web;

import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos;
import ec.edu.uce.fq.pasantias.documento.ConsultaDocumentos.ArchivoDeDocumento;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/** Respuesta única para descargar un PDF almacenado: adjunto, sin caché y sin que el navegador adivine el tipo. */
@Component
public class RespuestaPdf {

    private final AlmacenDocumentos almacen;

    public RespuestaPdf(AlmacenDocumentos almacen) {
        this.almacen = almacen;
    }

    public ResponseEntity<Resource> de(ArchivoDeDocumento archivo) {
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(archivo.nombreOriginal(), StandardCharsets.UTF_8).build().toString())
            .header("X-Content-Type-Options", "nosniff")
            .body(new FileSystemResource(almacen.ubicar(archivo.ruta())));
    }
}
