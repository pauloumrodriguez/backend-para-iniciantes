package com.livro.reservas.testes;

import java.time.Duration;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;

/** Requisições HTTP de verdade, contra o Tomcat da porta aleatória. */
@TestComponent
public class ClienteDaApi {

    private final TestRestTemplate http;

    ClienteDaApi(TestRestTemplate http) {
        this.http = http;
    }

    /** Status, cabeçalhos, corpo (JSON) e tempo de uma resposta. */
    public record Resposta(int status, HttpHeaders cabecalhos, String texto,
            Duration tempo) {

        public DocumentContext json() {
            return JsonPath.parse(texto);
        }

        public String tipo() {
            String type = json().read("$.type");
            return type.substring(type.lastIndexOf('/') + 1);
        }
    }

    public Resposta get(Long usuarioId, String uri) {
        return enviar(HttpMethod.GET, usuarioId, uri, null);
    }

    public Resposta post(Long usuarioId, String uri, Object corpo) {
        return enviar(HttpMethod.POST, usuarioId, uri, corpo);
    }

    private Resposta enviar(HttpMethod metodo, Long usuarioId, String uri,
            Object corpo) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        if (usuarioId != null) {
            cabecalhos.set("X-Usuario-Id", usuarioId.toString());
        }
        long antes = System.nanoTime();
        ResponseEntity<String> r = http.exchange(uri, metodo,
                new HttpEntity<>(corpo, cabecalhos), String.class);
        Duration tempo = Duration.ofNanos(System.nanoTime() - antes);
        return new Resposta(r.getStatusCode().value(), r.getHeaders(),
                r.getBody(), tempo);
    }
}
