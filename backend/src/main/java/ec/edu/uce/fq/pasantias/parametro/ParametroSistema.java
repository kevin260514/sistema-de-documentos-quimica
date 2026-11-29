
package ec.edu.uce.fq.pasantias.parametro;

import ec.edu.uce.fq.pasantias.usuario.Usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "parametro_sistema")
public class ParametroSistema {

    private static final int LONGITUD_MAXIMA_CLAVE = 100;
    private static final int LONGITUD_MAXIMA_DESCRIPCION = 500;

    @Id
    @Column(
        name = "clave",
        nullable = false,
        length = LONGITUD_MAXIMA_CLAVE,
        updatable = false
    )
    private String clave;

    @Column(name = "valor", columnDefinition = "text")
    private String valor;

    @Column(
        name = "descripcion",
        nullable = false,
        length = LONGITUD_MAXIMA_DESCRIPCION
    )
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actualizado_por")
    private Usuario actualizadoPor;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    /**
     * Constructor requerido por JPA.
     */
    protected ParametroSistema() {
    }

    public ParametroSistema(
        String clave,
        String valor,
        String descripcion,
        Usuario actualizadoPor,
        Instant actualizadoEn
    ) {
        this.clave = validarTexto(
            clave,
            "clave",
            LONGITUD_MAXIMA_CLAVE
        );

        this.descripcion = validarTexto(
            descripcion,
            "descripcion",
            LONGITUD_MAXIMA_DESCRIPCION
        );

        this.valor = valor;
        this.actualizadoPor = actualizadoPor;
        this.actualizadoEn = Objects.requireNonNull(
            actualizadoEn,
            "actualizadoEn"
        );
    }

    // Operaciones de dominio

    public void actualizarValor(
        String nuevoValor,
        Usuario responsable,
        Instant fechaActualizacion
    ) {
        registrarActualizacion(
            responsable,
            fechaActualizacion
        );

        this.valor = nuevoValor;
    }

    public void actualizarDescripcion(
        String nuevaDescripcion,
        Usuario responsable,
        Instant fechaActualizacion
    ) {
        String descripcionValidada = validarTexto(
            nuevaDescripcion,
            "descripcion",
            LONGITUD_MAXIMA_DESCRIPCION
        );

        registrarActualizacion(
            responsable,
            fechaActualizacion
        );

        this.descripcion = descripcionValidada;
    }

    // Metodos internos

    private void registrarActualizacion(
        Usuario responsable,
        Instant fechaActualizacion
    ) {
        Objects.requireNonNull(
            fechaActualizacion,
            "fechaActualizacion"
        );

        if (fechaActualizacion.isBefore(actualizadoEn)) {
            throw new IllegalArgumentException(
                "La fecha de actualizacion no puede "
                    + "preceder a la actualizacion anterior"
            );
        }

        this.actualizadoPor = responsable;
        this.actualizadoEn = fechaActualizacion;
    }

    private static String validarTexto(
        String valor,
        String campo,
        int longitudMaxima
    ) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                campo + " no puede estar vacio"
            );
        }

        String texto = valor.strip();

        if (texto.length() > longitudMaxima) {
            throw new IllegalArgumentException(
                campo + " supera la longitud maxima de "
                    + longitudMaxima + " caracteres"
            );
        }

        return texto;
    }

    // Metodos de consulta

    public String getClave() {
        return clave;
    }

    public String getValor() {
        return valor;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public Usuario getActualizadoPor() {
        return actualizadoPor;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }
}
