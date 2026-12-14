package ec.edu.uce.fq.pasantias.common;

import ec.edu.uce.fq.pasantias.academico.ConflictoAcademicoException;
import ec.edu.uce.fq.pasantias.academico.DatoAcademicoNoEncontradoException;
import ec.edu.uce.fq.pasantias.documento.ArchivoDemasiadoGrandeException;
import ec.edu.uce.fq.pasantias.documento.ArchivoInvalidoException;
import ec.edu.uce.fq.pasantias.documento.DocumentoNoEncontradoException;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException;
import ec.edu.uce.fq.pasantias.pasantia.SolicitudIncompletaException;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import ec.edu.uce.fq.pasantias.pasantia.TransicionInvalidaException;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Convierte las excepciones en respuestas JSON uniformes (RFC 9457, "ProblemDetail").
 * El frontend lee el campo "detail" para mostrar el mensaje al usuario.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * Errores de validación con el mensaje del primer campo en "detail" y la lista completa en "errores",
     * para que el formulario explique qué corregir.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request
    ) {
        List<ErrorDeCampo> errores = ex.getBindingResult().getAllErrors().stream()
            .map(error -> new ErrorDeCampo(
                error instanceof FieldError campo ? campo.getField() : error.getObjectName(),
                Objects.requireNonNullElse(error.getDefaultMessage(), "Valor no válido.")))
            .toList();
        ProblemDetail problema = ex.getBody();
        problema.setDetail(errores.isEmpty() ? "Revisa los datos enviados." : errores.getFirst().mensaje());
        problema.setProperty("errores", errores);
        return handleExceptionInternal(ex, problema, headers, status, request);
    }

    public record ErrorDeCampo(String campo, String mensaje) {}

    @ExceptionHandler(TransicionInvalidaException.class)
    ProblemDetail transicionInvalida(TransicionInvalidaException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problema.setTitle("Transición de estado no permitida");
        return problema;
    }

    @ExceptionHandler(TramiteNoEncontradoException.class)
    ProblemDetail tramiteNoEncontrado(TramiteNoEncontradoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("Trámite no encontrado");
        return problema;
    }

    /** Incluye "codigo" para que el cliente distinga una versión desactualizada de un trámite ya enviado. */
    @ExceptionHandler(EdicionRechazadaException.class)
    ProblemDetail edicionRechazada(EdicionRechazadaException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problema.setTitle("Edición no permitida");
        problema.setProperty("codigo", ex.getMotivo().name());
        return problema;
    }

    @ExceptionHandler(DocumentoNoEncontradoException.class)
    ProblemDetail documentoNoEncontrado(DocumentoNoEncontradoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("Documento no encontrado");
        return problema;
    }

    @ExceptionHandler(ArchivoInvalidoException.class)
    ProblemDetail archivoInvalido(ArchivoInvalidoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problema.setTitle("Archivo no válido");
        return problema;
    }

    @ExceptionHandler(ArchivoDemasiadoGrandeException.class)
    ProblemDetail archivoDemasiadoGrande(ArchivoDemasiadoGrandeException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, ex.getMessage());
        problema.setTitle("Archivo demasiado grande");
        return problema;
    }

    /** Incluye "faltantes" para que el estudiante sepa qué completar antes de enviar. */
    @ExceptionHandler(SolicitudIncompletaException.class)
    ProblemDetail solicitudIncompleta(SolicitudIncompletaException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(422), ex.getMessage());
        problema.setTitle("Solicitud incompleta");
        problema.setProperty("faltantes", ex.getFaltantes());
        return problema;
    }

    @ExceptionHandler(DatoAcademicoNoEncontradoException.class)
    ProblemDetail datoAcademicoNoEncontrado(DatoAcademicoNoEncontradoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("Dato académico no encontrado");
        return problema;
    }

    @ExceptionHandler(ConflictoAcademicoException.class)
    ProblemDetail conflictoAcademico(ConflictoAcademicoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problema.setTitle("Conflicto con los datos académicos");
        return problema;
    }
}
