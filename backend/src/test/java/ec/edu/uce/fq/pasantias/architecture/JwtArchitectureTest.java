package ec.edu.uce.fq.pasantias.architecture;

import ec.edu.uce.fq.pasantias.auth.jwt.JwtService;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtClaimsValidator;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtAuthorityConverter;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtPasswordChangeAuthorizationManager;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtPropertiesValidator;
import ec.edu.uce.fq.pasantias.auth.model.AccessToken;
import ec.edu.uce.fq.pasantias.auth.service.AuthenticationService;
import ec.edu.uce.fq.pasantias.auth.service.AuthenticationTransactionService;
import ec.edu.uce.fq.pasantias.config.JwtConfig;
import ec.edu.uce.fq.pasantias.usuario.Usuario;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class JwtArchitectureTest {

    private static final String BASE_PACKAGE =
        "ec.edu.uce.fq.pasantias";

    private static JavaClasses classes;

    @BeforeAll
    static void importarClases() {

        classes = new ClassFileImporter()

            .withImportOption(
                new ImportOption.DoNotIncludeTests()
            )

            .importPackages(BASE_PACKAGE);
    }

    @Test
    void jwtServiceNoDebeDependerDeRepositorios() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtService.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")

            .because(
                "JWT generation must remain independent "
                    + "from database repositories"
            )

            .check(classes);
    }

    @Test
    void jwtServiceNoDebeDependerDePasswordEncoder() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtService.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAPackage(
                "org.springframework.security.crypto.password.."
            )

            .because(
                "JWT generation must not verify passwords"
            )

            .check(classes);
    }

    @Test
    void jwtServiceNoDebeDependerDeEntidadUsuario() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtService.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(
                Usuario.class.getName()
            )

            .because(
                "JWT generation must consume AuthResult "
                    + "instead of persistent user entities"
            )

            .check(classes);
    }

    @Test
    void jwtServiceNoDebeDependerDePersistencia() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtService.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..persistence..",
                "jakarta.persistence..",
                "org.springframework.data..",
                "org.springframework.jdbc.."
            )

            .because(
                "Access token generation must not "
                    + "perform persistence operations"
            )

            .check(classes);
    }

    @Test
    void jwtServiceNoDebeGestionarTransacciones() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtService.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "org.springframework.transaction..",
                "jakarta.transaction.."
            )

            .because(
                "JWT generation must remain independent "
                    + "from transaction management"
            )

            .check(classes);
    }

    @Test
    void authenticationServiceNoDebeDependerDeJwtService() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                AuthenticationService.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(
                JwtService.class.getName()
            )

            .because(
                "Credential authentication and JWT issuance "
                    + "must remain separate responsibilities"
            )

            .check(classes);
    }

    @Test
    void authenticationTransactionServiceNoDebeGenerarJwt() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                AuthenticationTransactionService.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAPackage("..auth.jwt..")

            .because(
                "JWT issuance must be coordinated by SessionService "
                    + "without coupling credential authentication to JWT generation"
            )

            .check(classes);
    }

    @Test
    void jwtClaimsValidatorNoDebeConsultarRepositorios() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtClaimsValidator.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")

            .because(
                "JWT claims validation must remain "
                    + "independent from repositories"
            )

            .check(classes);
    }

    @Test
    void jwtClaimsValidatorNoDebeDependerDePersistencia() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtClaimsValidator.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..persistence..",
                "jakarta.persistence..",
                "org.springframework.data..",
                "org.springframework.jdbc.."
            )

            .because(
                "Claims validation must not modify "
                    + "persistent application state"
            )

            .check(classes);
    }

    @Test
    void jwtAuthorityConverterNoDebeConsultarRepositorios() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtAuthorityConverter.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")

            .because(
                "Authority conversion must use validated claims"
            )

            .check(classes);
    }

    @Test
    void jwtAuthorityConverterNoDebeDependerDePersistencia() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtAuthorityConverter.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..persistence..",
                "jakarta.persistence..",
                "org.springframework.data..",
                "org.springframework.jdbc.."
            )

            .because(
                "Authority conversion must not "
                    + "perform persistence operations"
            )

            .check(classes);
    }

    @Test
    void passwordChangeManagerNoDebeConsultarRepositorios() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtPasswordChangeAuthorizationManager.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")

            .because(
                "The current password change authorization "
                    + "policy must evaluate authenticated JWT claims"
            )

            .check(classes);
    }

    @Test
    void passwordChangeManagerNoDebeDependerDeServicios() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtPasswordChangeAuthorizationManager.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAPackage("..auth.service..")

            .because(
                "Request authorization must not "
                    + "repeat credential authentication"
            )

            .check(classes);
    }

    @Test
    void accessTokenNoDebeDependerDeServicios() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                AccessToken.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..service..",
                "..provider..",
                "..persistence..",
                "..config.."
            )

            .because(
                "AccessToken must remain an independent value model"
            )

            .check(classes);
    }

    @Test
    void accessTokenNoDebeDependerDeSpringSecurity() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                AccessToken.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .resideInAPackage(
                "org.springframework.security.."
            )

            .because(
                "AccessToken must not depend on "
                    + "the security framework"
            )

            .check(classes);
    }

    @Test
    void jwtPropertiesValidatorNoDebeConsultarRepositorios() {

        noClasses()

            .that()
            .haveFullyQualifiedName(
                JwtPropertiesValidator.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")

            .because(
                "Cryptographic configuration must be "
                    + "validated independently from repositories"
            )

            .check(classes);
    }

    @Test
    void configuracionJwtDebeCentralizarImplementacionesNimbus() {

        noClasses()

            .that()
            .doNotHaveFullyQualifiedName(
                JwtConfig.class.getName()
            )

            .should()
            .dependOnClassesThat()
            .haveSimpleNameStartingWith("NimbusJwt")

            .because(
                "Concrete JWT encoder and decoder "
                    + "implementations must remain centralized"
            )

            .check(classes);
    }

    @Test
    void proveedoresAuthNoDebenDependerDeJwt() {

        noClasses()

            .that()
            .resideInAPackage("..auth.provider..")

            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..auth.jwt..",
                "org.springframework.security.oauth2.jwt.."
            )

            .because(
                "Authentication providers must remain "
                    + "independent from token generation"
            )

            .check(classes);
    }
}
