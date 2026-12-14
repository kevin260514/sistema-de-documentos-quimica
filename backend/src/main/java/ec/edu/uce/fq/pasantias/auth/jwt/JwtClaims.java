package ec.edu.uce.fq.pasantias.auth.jwt;

public final class JwtClaims {

    public static final String TOKEN_TYPE = "at+jwt";

    public static final String HEADER_ALGORITHM = "alg";

    public static final String HEADER_TYPE = "typ";

    public static final String ALGORITHM = "HS256";

    public static final String SUBJECT = "sub";

    public static final String ISSUER = "iss";

    public static final String AUDIENCE = "aud";

    public static final String ISSUED_AT = "iat";

    public static final String EXPIRES_AT = "exp";

    public static final String NOT_BEFORE = "nbf";

    public static final String JWT_ID = "jti";

    public static final String ROLES = "roles";

    public static final String AUTH_ORIGIN = "auth_origin";

    public static final String PASSWORD_CHANGE_REQUIRED =
        "password_change_required";

    public static final String SESSION_ID = "sid";

    public static final String ROLE_PREFIX = "ROLE_";

    private JwtClaims() {
    }
}
