package com.livro.reservas.testes;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Configuração única dos testes de integração. Classes com a mesma
 * configuração compartilham o contexto, e com ele o contêiner.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@Import({PostgresDeTeste.class, RelogioDeTeste.class, CenarioDeTeste.class})
@Tag("integracao")
public @interface TesteDeIntegracao {
}
