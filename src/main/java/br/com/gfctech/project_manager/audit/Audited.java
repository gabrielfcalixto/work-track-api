package br.com.gfctech.project_manager.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um método de serviço que precisa ficar registrado na trilha de auditoria.
 * O id da entidade vem do retorno (getId()/id()) ou do primeiro parâmetro Long.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {

    String action();

    String entity();
}
