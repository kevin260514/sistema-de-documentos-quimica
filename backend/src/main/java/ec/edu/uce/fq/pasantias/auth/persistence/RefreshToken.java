
package ec.edu.uce.fq.pasantias.auth.persistence;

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
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    private static final int LONGITUD_MAXIMA_IP = 45;

    private static final Pattern FORMATO_HASH_SHA256 =
        Pattern.compile("^[0-9a-f]{64}$");

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "usuario_id",
        nullable = false,
        updatable = false
    )
    private Usuario usuario;

    @Column(
        name = "token_hash",
        nullable = false,
        length = 64,
        updatable = false
    )
    private String tokenHash;

    @Column(
        name = "emitido_en",
        nullable = false,
        updatable = false
    )
    private Instant emitidoEn;

    @Column(
        name = "expira_en",
        nullable = false,
        updatable = false
    )
    private Instant expiraEn;

    @Column(name = "revocado_en")
    private Instant revocadoEn;

    @Column(
        name = "ip",
        length = LONGITUD_MAXIMA_IP,
        updatable = false
    )
    private String ip;

    /**
     * Constructor requerido por JPA.
     */
    protected RefreshToken() {
    }

    public RefreshToken(
        Usuario usuario,
        String tokenHash,
        Instant emitidoEn,
        Instant expiraEn,
        String ip
    ) {
        this.id = UUID.randomUUID();
        this.usuario = Objects.requireNonNull(usuario, "usuario");
        this.tokenHash = validarTokenHash(tokenHash);
        this.emitidoEn = Objects.requireNonNull(
            emitidoEn,
            "emitidoEn"
        );
        this.expiraEn = validarExpiracion(
            emitidoEn,
            expiraEn
        );
        this.ip = validarIp(ip);
    }

    // Operaciones de estado

    public boolean estaRevocado() {
        return revocadoEn != null;
    }

    public boolean estaExpirado(Instant instanteActual) {
        Objects.requireNonNull(
            instanteActual,
            "instanteActual"
        );

        return !expiraEn.isAfter(instanteActual);
    }

    public boolean estaVigente(Instant instanteActual) {
        Objects.requireNonNull(
            instanteActual,
            "instanteActual"
        );

        return !estaRevocado()
            && !estaExpirado(instanteActual)
            && !instanteActual.isBefore(emitidoEn);
    }

    public void revocar(Instant fechaRevocacion) {
        Objects.requireNonNull(
            fechaRevocacion,
            "fechaRevocacion"
        );

        if (estaRevocado()) {
            return;
        }

        if (fechaRevocacion.isBefore(emitidoEn)) {
            throw new IllegalArgumentException(
                "La revocacion no puede preceder a la emision"
            );
        }

        this.revocadoEn = fechaRevocacion;
    }

    // Validaciones internas

    private static String validarTokenHash(String tokenHash) {
        if (tokenHash == null
                || !FORMATO_HASH_SHA256.matcher(tokenHash).matches()) {

            throw new IllegalArgumentException(
                "El hash debe contener 64 caracteres "
                    + "hexadecimales en minusculas"
            );
        }

        return tokenHash;
    }

    private static Instant validarExpiracion(
        Instant emitidoEn,
        Instant expiraEn
    ) {
        Objects.requireNonNull(expiraEn, "expiraEn");

        if (!expiraEn.isAfter(emitidoEn)) {
            throw new IllegalArgumentException(
                "La expiracion debe ser posterior a la emision"
            );
        }

        return expiraEn;
    }

    private static String validarIp(String ip) {
        if (ip == null) {
            return null;
        }

        String ipNormalizada = ip.strip();

        if (ipNormalizada.isEmpty()) {
            return null;
        }

        if (ipNormalizada.length() > LONGITUD_MAXIMA_IP) {
            throw new IllegalArgumentException(
                "La direccion IP supera la longitud permitida"
            );
        }

        return ipNormalizada;
    }

    // Metodos de consulta

    public UUID getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getEmitidoEn() {
        return emitidoEn;
    }

    public Instant getExpiraEn() {
        return expiraEn;
    }

    public Instant getRevocadoEn() {
        return revocadoEn;
    }

    public String getIp() {
        return ip;
    }
}
