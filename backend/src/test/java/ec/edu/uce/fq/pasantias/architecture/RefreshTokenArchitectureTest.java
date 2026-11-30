
package ec.edu.uce.fq.pasantias.architecture;

import ec.edu.uce.fq.pasantias.auth.cookie.RefreshTokenCookieService;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenGenerator;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenHasher;
import ec.edu.uce.fq.pasantias.auth.refresh.RefreshTokenOperations;
import ec.edu.uce.fq.pasantias.auth.service.AuthenticationTransactionService;
import ec.edu.uce.fq.pasantias.auth.service.RefreshTokenIssuer;
import ec.edu.uce.fq.pasantias.auth.service.RefreshTokenTransactionService;
import ec.edu.uce.fq.pasantias.auth.service.SessionService;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;

class RefreshTokenArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importarClases() {

        classes = new ClassFileImporter()
            .withImportOption(
                new ImportOption.DoNotIncludeTests()
            )
            .importPackages(
                "ec.edu.uce.fq.pasantias"
            );
    }

    @Test
    void soloAutenticacionTransaccionalDebeEmitirTokenInicial() {

        classes()
            .that()
            .haveFullyQualifiedName(
                RefreshTokenIssuer.class.getName()
            )
            .should()
            .onlyHaveDependentClassesThat()
            .haveFullyQualifiedName(
                AuthenticationTransactionService.class.getName()
            )
            .check(classes);
    }

    @Test
    void coordinadorNoDebeDependerDePersistencia() {

        noClasses()
            .that()
            .haveFullyQualifiedName(
                SessionService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..persistence..",
                "jakarta.persistence..",
                "org.springframework.data..",
                "org.springframework.jdbc.."
            )
            .check(classes);
    }

    @Test
    void coordinadorDebeUtilizarAbstraccion() {

        classes()
            .that()
            .haveFullyQualifiedName(
                SessionService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(
                RefreshTokenOperations.class.getName()
            )
            .check(classes);

        noClasses()
            .that()
            .haveFullyQualifiedName(
                SessionService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(
                RefreshTokenTransactionService.class.getName()
            )
            .check(classes);
    }

    @Test
    void operacionesCriptograficasDebenSerIndependientes() {

        noClasses()
            .that()
            .haveFullyQualifiedName(
                RefreshTokenGenerator.class.getName()
            )
            .or()
            .haveFullyQualifiedName(
                RefreshTokenHasher.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..auth.persistence..",
                "..auth.service..",
                "org.springframework.transaction..",
                "jakarta.persistence..",
                "org.springframework.data.."
            )
            .check(classes);
    }

    @Test
    void cookiesNoDebenAdministrarPersistencia() {

        noClasses()
            .that()
            .haveFullyQualifiedName(
                RefreshTokenCookieService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "..auth.persistence..",
                "..auth.service..",
                "jakarta.persistence..",
                "org.springframework.transaction.."
            )
            .check(classes);
    }

    @Test
    void serviciosTransaccionalesNoDebenDependerDeHttp() {

        noClasses()
            .that()
            .resideInAPackage("..auth.service..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "jakarta.servlet..",
                "org.springframework.web..",
                "..auth.cookie.."
            )
            .check(classes);
    }

    @Test
    void modelosDebenPermanecerIndependientesDelFramework() {

        noClasses()
            .that()
            .resideInAPackage("..auth.model..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "org.springframework..",
                "jakarta.persistence..",
                "jakarta.servlet.."
            )
            .check(classes);
    }
}
