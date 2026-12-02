package ec.edu.uce.fq.pasantias.usuario;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EdicionUsuarios {

    private final UsuarioRepository usuarios;

    public EdicionUsuarios(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional
    public boolean editar(UUID id, String nombres, String apellidos, String correo) {
        var usuario = usuarios.findByIdForUpdate(id);
        if (usuario.isEmpty()) {
            return false;
        }
        usuario.get().actualizarDatosPersonales(nombres, apellidos, correo);
        usuarios.flush();
        return true;
    }
}
