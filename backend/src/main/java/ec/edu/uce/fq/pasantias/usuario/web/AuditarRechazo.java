package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios.Operacion;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@interface AuditarRechazo {
    Operacion value();
}
