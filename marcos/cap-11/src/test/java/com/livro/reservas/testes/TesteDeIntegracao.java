package com.livro.reservas.testes;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Configuração única dos testes de integração. Classes com a mesma
 * configuração compartilham o contexto, e com ele o contêiner.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({PostgresDeTeste.class, RelogioDeTeste.class, CenarioDeTeste.class,
        ClienteDaApi.class})
@ActiveProfiles("teste")
@Tag("integracao")
public @interface TesteDeIntegracao {
}
