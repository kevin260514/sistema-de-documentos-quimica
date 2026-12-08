package ec.edu.uce.fq.pasantias.pasantia.web;

import ec.edu.uce.fq.pasantias.pasantia.ConsultaDetalleTramite;
import ec.edu.uce.fq.pasantias.pasantia.DatosBorrador;
import ec.edu.uce.fq.pasantias.pasantia.DetalleTramite;
import ec.edu.uce.fq.pasantias.pasantia.EditarBorrador;
import ec.edu.uce.fq.pasantias.pasantia.EntidadReceptora;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Detalle y edición del trámite propio del estudiante (SPEC-009). */
@RestController
public class DetalleTramiteController {

    private final ConsultaDetalleTramite consulta;
    private final EditarBorrador editarBorrador;

    public DetalleTramiteController(ConsultaDetalleTramite consulta, EditarBorrador editarBorrador) {
        this.consulta = consulta;
        this.editarBorrador = editarBorrador;
    }

    @GetMapping("/api/pasantias/mias/{id}")
    public ResponseEntity<DetalleTramite> detalle(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        DetalleTramite detalle = consulta.buscar(usuario(jwt), id).orElseThrow(TramiteNoEncontradoException::new);
        return sinCache(detalle);
    }

    @PutMapping("/api/pasantias/mias/{id}")
    public ResponseEntity<DetalleTramite> guardar(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable("id") UUID id,
        @Valid @RequestBody BorradorSolicitud solicitud
    ) {
        return sinCache(editarBorrador.ejecutar(usuario(jwt), id, solicitud.version(), solicitud.datos()));
    }

    private static UUID usuario(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static ResponseEntity<DetalleTramite> sinCache(DetalleTramite detalle) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(detalle);
    }

    public record BorradorSolicitud(
        @NotNull @PositiveOrZero Long version,
        @Valid EntidadSolicitud entidad,
        @Size(max = 150) String tutorEmpresarial,
        @Size(max = 150) String tutorAcademico,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        @Positive Integer horas
    ) {
        @AssertTrue(message = "La fecha de fin debe ser posterior a la fecha de inicio.")
        public boolean isFechasEnOrden() {
            return fechaInicio == null || fechaFin == null || fechaFin.isAfter(fechaInicio);
        }

        DatosBorrador datos() {
            return new DatosBorrador(entidad == null ? null : entidad.datos(),
                tutorEmpresarial, tutorAcademico, fechaInicio, fechaFin, horas);
        }
    }

    public record EntidadSolicitud(
        @NotBlank @Pattern(regexp = "[0-9]{13}", message = "El RUC debe tener 13 dígitos.") String ruc,
        @NotBlank @Size(max = 200) String nombre,
        @Size(max = 250) String direccion,
        @Size(max = 150) String contactoNombre,
        @Email @Size(max = 150) String contactoCorreo,
        @Size(max = 30) String contactoTelefono
    ) {
        EntidadReceptora datos() {
            return new EntidadReceptora(ruc, nombre, direccion, contactoNombre, contactoCorreo, contactoTelefono);
        }
    }
}
