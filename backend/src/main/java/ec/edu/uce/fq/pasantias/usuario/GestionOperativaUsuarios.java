package ec.edu.uce.fq.pasantias.usuario;

import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;
import ec.edu.uce.fq.pasantias.auth.policy.PasswordPolicy;
import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios.Accion;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GestionOperativaUsuarios {

    private final UsuarioRepository usuarios;
    private final AuditoriaUsuarios auditoria;
    private final PasswordPolicy passwordPolicy;
    private final PasswordEncoder passwordEncoder;

    public GestionOperativaUsuarios(UsuarioRepository usuarios, AuditoriaUsuarios auditoria,
                                     PasswordPolicy passwordPolicy, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.auditoria = auditoria;
        this.passwordPolicy = passwordPolicy;
        this.passwordEncoder = passwordEncoder;
    }

    public Resultado cambiarEstado(UUID actor, UUID id, boolean activo) {
        Accion accion = activo ? Accion.CUENTA_REACTIVADA : Accion.CUENTA_DESACTIVADA;
        return modificar(actor, id, accion, usuario -> {
            if (usuario.isActivo() == activo) {
                return false;
            }
            if (activo) {
                usuario.activar();
            } else {
                usuario.desactivar();
            }
            return true;
        });
    }

    public Resultado cambiarRoles(UUID actor, UUID id, Set<Rol> roles) {
        if (roles.isEmpty() || roles.contains(Rol.ADMIN)) {
            return Resultado.ROLES_INVALIDOS;
        }
        return modificar(actor, id, Accion.ROLES_MODIFICADOS, usuario -> {
            Set<Rol> actuales = usuario.getRoles();
            if (actuales.equals(roles)) {
                return false;
            }
            actuales.stream().filter(rol -> !roles.contains(rol)).forEach(usuario::retirarRol);
            roles.forEach(usuario::asignarRol);
            return true;
        });
    }

    public Resultado restablecerPassword(UUID actor, UUID id, String temporal) {
        return modificar(actor, id, Accion.CONTRASENA_RESTABLECIDA, usuario -> {
            passwordPolicy.validarNuevaPassword(temporal);
            if (passwordEncoder.matches(temporal, usuario.getPasswordHash())) {
                throw new InvalidPasswordException("La contraseña temporal debe ser diferente.");
            }
            usuario.restablecerPasswordHash(passwordEncoder.encode(temporal));
            usuario.desbloquear();
            return true;
        });
    }

    private Resultado modificar(UUID actor, UUID id, Accion accion, Predicate<Usuario> cambio) {
        var resultado = usuarios.findByIdForUpdate(id);
        if (resultado.isEmpty()) {
            return Resultado.NO_ENCONTRADO;
        }
        Usuario usuario = resultado.get();
        if (usuario.tieneRol(Rol.ADMIN)) {
            return Resultado.CUENTA_PROTEGIDA;
        }
        if (cambio.test(usuario)) {
            auditoria.registrar(actor, id, accion);
        }
        return Resultado.ACTUALIZADO;
    }

    public enum Resultado {
        ACTUALIZADO, NO_ENCONTRADO, CUENTA_PROTEGIDA, ROLES_INVALIDOS
    }
}
