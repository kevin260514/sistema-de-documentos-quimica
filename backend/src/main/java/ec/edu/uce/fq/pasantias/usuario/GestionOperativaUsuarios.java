package ec.edu.uce.fq.pasantias.usuario;

import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class GestionOperativaUsuarios {

    private final UsuarioRepository usuarios;

    public GestionOperativaUsuarios(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public Resultado cambiarEstado(UUID id, boolean activo) {
        return modificar(id, activo ? Usuario::activar : Usuario::desactivar);
    }

    public Resultado cambiarRoles(UUID id, Set<Rol> roles) {
        if (roles.isEmpty() || roles.contains(Rol.ADMIN)) {
            return Resultado.ROLES_INVALIDOS;
        }
        return modificar(id, usuario -> {
            usuario.getRoles().stream()
                .filter(rol -> !roles.contains(rol))
                .forEach(usuario::retirarRol);
            roles.forEach(usuario::asignarRol);
        });
    }

    private Resultado modificar(UUID id, Consumer<Usuario> cambio) {
        var resultado = usuarios.findByIdForUpdate(id);
        if (resultado.isEmpty()) {
            return Resultado.NO_ENCONTRADO;
        }
        Usuario usuario = resultado.get();
        if (usuario.tieneRol(Rol.ADMIN)) {
            return Resultado.CUENTA_PROTEGIDA;
        }
        cambio.accept(usuario);
        return Resultado.ACTUALIZADO;
    }

    public enum Resultado {
        ACTUALIZADO, NO_ENCONTRADO, CUENTA_PROTEGIDA, ROLES_INVALIDOS
    }
}
