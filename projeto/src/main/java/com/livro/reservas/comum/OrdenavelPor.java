package com.livro.reservas.comum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Lista de ordenação de uma rota paginada; o id entra como desempate. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface OrdenavelPor {

    /** Campos do contrato aceitos em sort. */
    String[] value();
}
