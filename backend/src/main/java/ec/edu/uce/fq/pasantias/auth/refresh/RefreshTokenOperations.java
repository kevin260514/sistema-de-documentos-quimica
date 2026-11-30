
package ec.edu.uce.fq.pasantias.auth.refresh;

import ec.edu.uce.fq.pasantias.auth.model.RefreshTokenRotationResult;
import ec.edu.uce.fq.pasantias.auth.model.SessionRevocationResult;

import java.util.UUID;

public interface RefreshTokenOperations {

    RefreshTokenRotationResult rotarToken(
        String tokenValue,
        String ip
    );

    SessionRevocationResult revocarSesion(
        UUID usuarioId,
        UUID familiaId
    );

    SessionRevocationResult revocarTodasLasSesiones(
        UUID usuarioId
    );
}
