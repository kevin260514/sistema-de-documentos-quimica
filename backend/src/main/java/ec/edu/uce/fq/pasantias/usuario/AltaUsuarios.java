package ec.edu.uce.fq.pasantias.usuario;

import ec.edu.uce.fq.pasantias.auth.policy.PasswordPolicy;
import java.time.Clock;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AltaUsuarios {

    private final UsuarioRepository usuarios;
    private final PasswordPolicy passwordPolicy;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final AuditoriaUsuarios auditoria;

    public AltaUsuarios(UsuarioRepository usuarios, PasswordPolicy passwordPolicy,
                        PasswordEncoder passwordEncoder, Clock clock, AuditoriaUsuarios auditoria) {
        this.usuarios = usuarios;
        this.passwordPolicy = passwordPolicy;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.auditoria = auditoria;
    }

    @Transactional
    public UUID crear(UUID actor, String cedula, String nombres, String apellidos, String correo,
                      Rol rol, String passwordTemporal) {
        passwordPolicy.validarNuevaPassword(passwordTemporal);
        Usuario usuario = new Usuario(cedula, nombres, apellidos, correo,
            passwordEncoder.encode(passwordTemporal), clock.instant());
        usuario.asignarRol(rol);
        UUID id = usuarios.saveAndFlush(usuario).getId();
        auditoria.registrar(actor, id, AuditoriaUsuarios.Accion.CUENTA_CREADA);
        return id;
    }
}
