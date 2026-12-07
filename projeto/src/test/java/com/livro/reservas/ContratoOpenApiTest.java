package com.livro.reservas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.livro.reservas.testes.ClienteDaApi;
import com.livro.reservas.testes.TesteDeIntegracao;

/** O contrato publicado só muda quando o instantâneo versionado muda. */
@TesteDeIntegracao
class ContratoOpenApiTest {

    static final Path INSTANTANEO =
            Path.of("src/test/resources/contrato/openapi.json");
    static final Path ATUAL = Path.of("target/openapi-atual.json");

    @Autowired ClienteDaApi api;
    @Autowired ObjectMapper json;

    @Test
    void documentoPublicadoIgualAoInstantaneo() throws IOException {
        String atual = canonico(api.get(null, "/v3/api-docs").texto());
        Files.writeString(ATUAL, atual);
        if (Files.notExists(INSTANTANEO)) {
            fail("Sem instantâneo. Revise " + ATUAL + " e copie-o para "
                    + INSTANTANEO + ".");
        }
        List<String> esperado = Files.readAllLines(INSTANTANEO);
        List<String> obtido = atual.lines().toList();
        for (int i = 0; i < Math.min(esperado.size(), obtido.size()); i++) {
            assertThat(obtido.get(i))
                    .as("linha %d de %s (compare com %s)", i + 1,
                            INSTANTANEO, ATUAL)
                    .isEqualTo(esperado.get(i));
        }
        assertThat(obtido).hasSameSizeAs(esperado);
    }

    /** Chaves em ordem alfabética e sem "servers" (a porta é aleatória). */
    private String canonico(String documento) throws IOException {
        ObjectNode raiz = (ObjectNode) json.readTree(documento);
        raiz.remove("servers");
        return json.copy()
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .writerWithDefaultPrettyPrinter()
                .writeValueAsString(json.treeToValue(raiz, Object.class))
                + "\n";
    }
}
