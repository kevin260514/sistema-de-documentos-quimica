package ec.edu.uce.fq.pasantias.usuario;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EdicionUsuarios {

    private final UsuarioRepository usuarios;
    private final AuditoriaUsuarios auditoria;

    public EdicionUsuarios(UsuarioRepository usuarios, AuditoriaUsuarios auditoria) {
        this.usuarios = usuarios;
        this.auditoria = auditoria;
    }

    @Transactional
    public boolean editar(UUID actor, UUID id, String nombres, String apellidos, String correo) {
        var resultado = usuarios.findByIdForUpdate(id);
        if (resultado.isEmpty()) {
            return false;
        }
        Usuario usuario = resultado.get();
        String nombresAnteriores = usuario.getNombres();
        String apellidosAnteriores = usuario.getApellidos();
        String correoAnterior = usuario.getCorreo();
        usuario.actualizarDatosPersonales(nombres, apellidos, correo);
        if (!nombresAnteriores.equals(usuario.getNombres())
            || !apellidosAnteriores.equals(usuario.getApellidos())
            || !correoAnterior.equals(usuario.getCorreo())) {
            usuarios.flush();
            auditoria.registrar(actor, id, AuditoriaUsuarios.Accion.DATOS_PERSONALES_EDITADOS);
        }
        return true;
    }
}
