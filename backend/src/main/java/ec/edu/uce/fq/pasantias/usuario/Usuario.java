
package ec.edu.uce.fq.pasantias.usuario;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "cedula", nullable = false, length = 10)
    private String cedula;

    @Column(name = "nombres", nullable = false, length = 100)
    private String nombres;

    @Column(name = "apellidos", nullable = false, length = 100)
    private String apellidos;

    @Column(name = "correo", nullable = false, length = 150)
    private String correo;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "activo", nullable = false)
    private boolean activo;

    @Column(name = "intentos_fallidos", nullable = false)
    private short intentosFallidos;

    @Column(name = "bloqueado_hasta")
    private Instant bloqueadoHasta;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "debe_cambiar_password", nullable = false)
    private boolean debeCambiarPassword;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_origen", nullable = false, length = 20)
    private AuthOrigen authOrigen;

    @Column(name = "ultimo_acceso")
    private Instant ultimoAcceso;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
        name = "usuario_rol",
        joinColumns = @JoinColumn(name = "usuario_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false, length = 20)
    private Set<Rol> roles = new HashSet<>();

    /**
     * Constructor requerido por JPA.
     */
    protected Usuario() {
    }

    public Usuario(
        String cedula,
        String nombres,
        String apellidos,
        String correo,
        String passwordHash,
        Instant creadoEn
    ) {
        this.id = UUID.randomUUID();
        this.cedula = validarTexto(cedula, "cedula", 10);
        this.nombres = validarTexto(nombres, "nombres", 100);
        this.apellidos = validarTexto(apellidos, "apellidos", 100);
        this.correo = normalizarCorreo(correo);
        this.passwordHash = validarPasswordHash(passwordHash);
        this.creadoEn = Objects.requireNonNull(creadoEn, "creadoEn");

        this.activo = true;
        this.intentosFallidos = 0;
        this.debeCambiarPassword = true;
        this.authOrigen = AuthOrigen.LOCAL;
    }

    // Operaciones de identidad

    public void actualizarDatosPersonales(
        String nombres,
        String apellidos,
        String correo
    ) {
        String nuevosNombres = validarTexto(nombres, "nombres", 100);
        String nuevosApellidos = validarTexto(apellidos, "apellidos", 100);
        String nuevoCorreo = normalizarCorreo(correo);

        this.nombres = nuevosNombres;
        this.apellidos = nuevosApellidos;
        this.correo = nuevoCorreo;
    }

    // Operaciones de estado de cuenta

    public void activar() {
        this.activo = true;
    }

    public void desactivar() {
        this.activo = false;
    }

    public boolean estaBloqueado(Instant instanteActual) {
        Objects.requireNonNull(instanteActual, "instanteActual");

        return bloqueadoHasta != null
            && bloqueadoHasta.isAfter(instanteActual);
    }

    public void bloquearHasta(Instant fechaBloqueo) {
        this.bloqueadoHasta = Objects.requireNonNull(
            fechaBloqueo,
            "fechaBloqueo"
        );
    }

    public void desbloquear() {
        this.bloqueadoHasta = null;
        this.intentosFallidos = 0;
    }

    // Operaciones de autenticacion

    public void registrarIntentoFallido() {
        if (intentosFallidos < Short.MAX_VALUE) {
            this.intentosFallidos++;
        }
    }

    public void registrarAccesoExitoso(Instant fechaAcceso) {
        Objects.requireNonNull(fechaAcceso, "fechaAcceso");

        if (!activo || estaBloqueado(fechaAcceso)) {
            throw new IllegalStateException(
                "La cuenta no permite registrar un acceso exitoso"
            );
        }

        this.ultimoAcceso = fechaAcceso;
        this.intentosFallidos = 0;
        this.bloqueadoHasta = null;
    }

    public void cambiarPasswordHash(String nuevoPasswordHash) {
        this.passwordHash = validarPasswordHash(nuevoPasswordHash);
        this.debeCambiarPassword = false;
    }

    public void restablecerPasswordHash(String nuevoPasswordHash) {
        this.passwordHash = validarPasswordHash(nuevoPasswordHash);
        this.debeCambiarPassword = true;
    }

    public void exigirCambioPassword() {
        this.debeCambiarPassword = true;
    }

    // Operaciones de roles

    public void asignarRol(Rol rol) {
        roles.add(Objects.requireNonNull(rol, "rol"));
    }

    public void retirarRol(Rol rol) {
        roles.remove(Objects.requireNonNull(rol, "rol"));
    }

    public boolean tieneRol(Rol rol) {
        return roles.contains(Objects.requireNonNull(rol, "rol"));
    }

    // Validaciones internas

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

    private static String normalizarCorreo(String correo) {
        String correoNormalizado = validarTexto(correo, "correo", 150)
            .toLowerCase(Locale.ROOT);

        return validarTexto(correoNormalizado, "correo", 150);
    }

    private static String validarPasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException(
                "El hash de la contrasena no puede estar vacio"
            );
        }

        if (passwordHash.length() > 255) {
            throw new IllegalArgumentException(
                "El hash de la contrasena supera la longitud permitida"
            );
        }

        return passwordHash;
    }

    // Metodos de consulta

    public UUID getId() {
        return id;
    }

    public String getCedula() {
        return cedula;
    }

    public String getNombres() {
        return nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public String getCorreo() {
        return correo;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isActivo() {
        return activo;
    }

    public short getIntentosFallidos() {
        return intentosFallidos;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public boolean isDebeCambiarPassword() {
        return debeCambiarPassword;
    }

    public AuthOrigen getAuthOrigen() {
        return authOrigen;
    }

    public Instant getUltimoAcceso() {
        return ultimoAcceso;
    }

    public Set<Rol> getRoles() {
        return Set.copyOf(roles);
    }
}
