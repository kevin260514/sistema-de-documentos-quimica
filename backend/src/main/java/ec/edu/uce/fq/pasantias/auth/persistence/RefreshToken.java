

package ec.edu.uce.fq.pasantias.auth.persistence;

import ec.edu.uce.fq.pasantias.usuario.Usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    private static final int LONGITUD_MAXIMA_IP = 45;

    private static final Duration DURACION_MAXIMA =
        Duration.ofHours(8);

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
        name = "familia_id",
        nullable = false,
        updatable = false
    )
    private UUID familiaId;

    @Column(
        name = "rotado_desde_id",
        updatable = false
    )
    private UUID rotadoDesdeId;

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

    @Enumerated(EnumType.STRING)
    @Column(
        name = "motivo_revocacion",
        length = 40
    )
    private RefreshTokenRevocationReason motivoRevocacion;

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

    /**
     * Crea el token inicial de una nueva familia.
     */
    public RefreshToken(
        Usuario usuario,
        String tokenHash,
        Instant emitidoEn,
        Instant expiraEn,
        String ip
    ) {
        this(
            usuario,
            tokenHash,
            UUID.randomUUID(),
            null,
            emitidoEn,
            expiraEn,
            ip
        );
    }

    /**
     * Constructor interno para tokens iniciales y rotados.
     */
    private RefreshToken(
        Usuario usuario,
        String tokenHash,
        UUID familiaId,
        UUID rotadoDesdeId,
        Instant emitidoEn,
        Instant expiraEn,
        String ip
    ) {
        this.id = UUID.randomUUID();

        this.usuario = Objects.requireNonNull(
            usuario,
            "usuario"
        );

        this.tokenHash = validarTokenHash(tokenHash);

        this.familiaId = Objects.requireNonNull(
            familiaId,
            "familiaId"
        );

        this.rotadoDesdeId = rotadoDesdeId;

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

    // Operaciones de rotacion

    /**
     * Crea el sucesor de un token previamente revocado
     * por rotacion.
     *
     * La persistencia y atomicidad de la operacion
     * corresponden al servicio transaccional.
     */
    public RefreshToken crearSucesor(
        String nuevoTokenHash,
        Instant instanteEmision,
        String nuevaIp
    ) {
        Objects.requireNonNull(
            instanteEmision,
            "instanteEmision"
        );

        if (!fueRotado()) {
            throw new IllegalStateException(
                "El token predecesor no fue rotado"
            );
        }

        if (instanteEmision.isBefore(revocadoEn)) {
            throw new IllegalArgumentException(
                "La emision no puede preceder a la rotacion"
            );
        }

        if (!instanteEmision.isBefore(expiraEn)) {
            throw new IllegalStateException(
                "La sesion ha expirado"
            );
        }

        String hashValidado =
            validarTokenHash(nuevoTokenHash);

        if (tokenHash.equals(hashValidado)) {
            throw new IllegalArgumentException(
                "El sucesor requiere un hash diferente"
            );
        }

        return new RefreshToken(
            usuario,
            hashValidado,
            familiaId,
            id,
            instanteEmision,
            expiraEn,
            nuevaIp
        );
    }

    // Operaciones de estado

    public boolean estaRevocado() {
        return revocadoEn != null;
    }

    public boolean fueRotado() {
        return estaRevocado()
            && motivoRevocacion
                == RefreshTokenRevocationReason.ROTACION;
    }

    public boolean esTokenInicial() {
        return rotadoDesdeId == null;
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

    /**
     * Conserva compatibilidad con las operaciones
     * de revocacion existentes.
     */
    public void revocar(Instant fechaRevocacion) {

        revocar(
            fechaRevocacion,
            RefreshTokenRevocationReason.ADMINISTRATIVA
        );
    }

    /**
     * Registra una revocacion permanente e idempotente.
     */
    public void revocar(
        Instant fechaRevocacion,
        RefreshTokenRevocationReason motivo
    ) {
        Objects.requireNonNull(
            fechaRevocacion,
            "fechaRevocacion"
        );

        Objects.requireNonNull(
            motivo,
            "motivo"
        );

        if (estaRevocado()) {
            return;
        }

        if (fechaRevocacion.isBefore(emitidoEn)) {
            throw new IllegalArgumentException(
                "La revocacion no puede preceder a la emision"
            );
        }

        if (motivo == RefreshTokenRevocationReason.ROTACION
                && !estaVigente(fechaRevocacion)) {

            throw new IllegalStateException(
                "Solo pueden rotarse tokens vigentes"
            );
        }

        this.revocadoEn = fechaRevocacion;
        this.motivoRevocacion = motivo;
    }

    // Validaciones internas

    private static String validarTokenHash(
        String tokenHash
    ) {
        if (tokenHash == null
                || !FORMATO_HASH_SHA256
                    .matcher(tokenHash)
                    .matches()) {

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
        Objects.requireNonNull(
            expiraEn,
            "expiraEn"
        );

        if (!expiraEn.isAfter(emitidoEn)) {

            throw new IllegalArgumentException(
                "La expiracion debe ser posterior a la emision"
            );
        }

        Duration duracion = Duration.between(
            emitidoEn,
            expiraEn
        );

        if (duracion.compareTo(DURACION_MAXIMA) > 0) {

            throw new IllegalArgumentException(
                "La vigencia del refresh token "
                    + "no puede superar ocho horas"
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

        if (ipNormalizada.codePoints().anyMatch(
                Character::isISOControl
            )) {

            throw new IllegalArgumentException(
                "La direccion IP contiene caracteres no permitidos"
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

    public UUID getFamiliaId() {
        return familiaId;
    }

    public UUID getRotadoDesdeId() {
        return rotadoDesdeId;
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

    public RefreshTokenRevocationReason getMotivoRevocacion() {
        return motivoRevocacion;
    }

    public String getIp() {
        return ip;
    }

    @Override
    public String toString() {
        return "RefreshToken[REDACTED]";
    }
}
