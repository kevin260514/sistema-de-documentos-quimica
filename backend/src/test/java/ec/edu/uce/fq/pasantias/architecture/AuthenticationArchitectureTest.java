
package ec.edu.uce.fq.pasantias.architecture;

import ec.edu.uce.fq.pasantias.auth.provider.AuthProvider;
import ec.edu.uce.fq.pasantias.auth.provider.LocalAuthProvider;
import ec.edu.uce.fq.pasantias.auth.service.AuthenticationService;
import ec.edu.uce.fq.pasantias.auth.service.AuthenticationTransactionService;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;

class AuthenticationArchitectureTest {

    private static final String BASE_PACKAGE =
        "ec.edu.uce.fq.pasantias";

    private static final String PROVIDER_PACKAGE =
        BASE_PACKAGE + ".auth.provider..";

    private static final String SERVICE_PACKAGE =
        BASE_PACKAGE + ".auth.service..";

    private static final String MODEL_PACKAGE =
        BASE_PACKAGE + ".auth.model..";

    private static JavaClasses clases;

    @BeforeAll
    static void importarClases() {

        clases = new ClassFileImporter()
            .withImportOption(
                new ImportOption.DoNotIncludeTests()
            )
            .importPackages(BASE_PACKAGE);
    }

    @Test
    @DisplayName("ARCH-AUTH-001: Solo el servicio transaccional puede depender de los proveedores")
    void soloServicioTransaccionalPuedeUtilizarProveedores() {

        noClasses()
            .that()
            .resideOutsideOfPackage(PROVIDER_PACKAGE)
            .and()
            .doNotHaveFullyQualifiedName(
                AuthenticationTransactionService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .resideInAPackage(PROVIDER_PACKAGE)
            .because(
                "la verificacion de credenciales debe pasar por el servicio transaccional"
            )
            .check(clases);
    }

    @Test
    @DisplayName("ARCH-AUTH-002: Los proveedores no deben depender de repositorios")
    void proveedoresNoDebenDependerDeRepositorios() {

        noClasses()
            .that()
            .resideInAPackage(PROVIDER_PACKAGE)
            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")
            .because(
                "la persistencia pertenece al servicio transaccional"
            )
            .check(clases);
    }

    @Test
    @DisplayName("ARCH-AUTH-003: Los proveedores no deben administrar transacciones")
    void proveedoresNoDebenAdministrarTransacciones() {

        noClasses()
            .that()
            .resideInAPackage(PROVIDER_PACKAGE)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "org.springframework.transaction..",
                "jakarta.transaction..",
                "javax.transaction.."
            )
            .because(
                "la frontera transaccional debe permanecer en el servicio correspondiente"
            )
            .check(clases);
    }

    @Test
    @DisplayName("ARCH-AUTH-004: El servicio transaccional debe depender de AuthProvider")
    void servicioTransaccionalDebeDependerDeAbstraccion() {

        classes()
            .that()
            .haveFullyQualifiedName(
                AuthenticationTransactionService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(
                AuthProvider.class.getName()
            )
            .because(
                "el servicio debe depender de una abstraccion"
            )
            .check(clases);

        noClasses()
            .that()
            .haveFullyQualifiedName(
                AuthenticationTransactionService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName(
                LocalAuthProvider.class.getName()
            )
            .because(
                "debe respetarse el principio de inversion de dependencias"
            )
            .check(clases);
    }

    @Test
    @DisplayName("ARCH-AUTH-005: El coordinador no debe depender de persistencia")
    void coordinadorNoDebeDependerDePersistencia() {

        noClasses()
            .that()
            .haveFullyQualifiedName(
                AuthenticationService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .haveSimpleNameEndingWith("Repository")
            .because(
                "el coordinador debe delegar las operaciones persistentes"
            )
            .check(clases);

        noClasses()
            .that()
            .haveFullyQualifiedName(
                AuthenticationService.class.getName()
            )
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "jakarta.persistence..",
                "org.hibernate..",
                "org.springframework.data..",
                "java.sql..",
                "javax.sql.."
            )
            .because(
                "el coordinador no debe conocer detalles de persistencia"
            )
            .check(clases);
    }

    @Test
    @DisplayName("ARCH-AUTH-006: Los modelos no deben depender de servicios o proveedores")
    void modelosNoDebenDependerDeServicios() {

        noClasses()
            .that()
            .resideInAPackage(MODEL_PACKAGE)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                SERVICE_PACKAGE,
                PROVIDER_PACKAGE
            )
            .because(
                "los modelos deben permanecer independientes de los servicios"
            )
            .check(clases);
    }

    @Test
    @DisplayName("ARCH-AUTH-007: Solo AuthenticationService puede depender del servicio transaccional")
    void soloCoordinadorPuedeUtilizarServicioTransaccional() {

        classes()
            .that()
            .haveFullyQualifiedName(
                AuthenticationTransactionService.class.getName()
            )
            .should()
            .onlyHaveDependentClassesThat()
            .haveFullyQualifiedName(
                AuthenticationService.class.getName()
            )
            .because(
                "AuthenticationService debe ser el punto de entrada del flujo de autenticacion"
            )
            .check(clases);
    }

    @Test
    @DisplayName("ARCH-AUTH-008: Los proveedores no deben depender de servicios de autenticacion")
    void proveedoresNoDebenDependerDeServicios() {

        noClasses()
            .that()
            .resideInAPackage(PROVIDER_PACKAGE)
            .should()
            .dependOnClassesThat()
            .resideInAPackage(SERVICE_PACKAGE)
            .because(
                "los proveedores no deben generar dependencias circulares"
            )
            .check(clases);
    }
}
