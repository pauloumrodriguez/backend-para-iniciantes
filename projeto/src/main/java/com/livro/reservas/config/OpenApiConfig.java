package com.livro.reservas.config;

import java.util.ArrayList;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
class OpenApiConfig {

    @Bean
    OpenAPI documentoDaApi() {
        return new OpenAPI().info(new Info()
                .title("Sistema de Reserva de Salas")
                .version("1.0.0")
                .description("API de reservas de salas de reunião."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement()
                        .addList("bearerAuth"));       // vale para todas
    }

    /** O que vale para todas as operações, declarado uma única vez. */
    @Bean
    OpenApiCustomizer contratoComum() {
        return api -> {
            api.getComponents().addSchemas("Problema", esquemaDoProblema());
            api.getPaths().values().stream()
                    .flatMap(caminho -> caminho.readOperations().stream())
                    .forEach(OpenApiConfig::respostasComuns);
            api.getComponents().getSchemas().forEach((nome, esquema) -> {
                if (nome.endsWith("Request")) {            // entrada estrita
                    esquema.setAdditionalProperties(false);
                }
                if (nome.endsWith("Response")) {           // sempre presentes
                    esquema.setRequired(
                            new ArrayList<>(esquema.getProperties().keySet()));
                }
            });
        };
    }

    private static void respostasComuns(Operation operacao) {
        ApiResponses respostas = operacao.getResponses();
        if (operacao.getRequestBody() != null
                || operacao.getParameters() != null) {     // há entrada
            respostas.putIfAbsent("400", erro("Requisição inválida"));
        }
        if (operacao.getSecurity() == null) {            // exige token
            respostas.putIfAbsent("401", erro("Token ausente ou inválido,"
                    + " ou usuário desativado (RN12)"));
        }
        respostas.putIfAbsent("500", erro("Erro interno"));
        respostas.forEach((codigo, resposta) -> {
            if (codigo.charAt(0) >= '4') {           // todo erro é Problema
                resposta.setContent(conteudoDoProblema());
            }
        });
    }

    /** Uma resposta de erro só com a descrição; o conteúdo vem depois. */
    private static ApiResponse erro(String descricao) {
        return new ApiResponse().description(descricao);
    }

    /** application/problem+json apontando para o esquema Problema. */
    private static Content conteudoDoProblema() {
        return new Content().addMediaType("application/problem+json",
                new MediaType().schema(new Schema<>()
                        .$ref("#/components/schemas/Problema")));
    }

    /** Os cinco membros da RFC 9457 e as extensões do catálogo (Cap. 7). */
    private static Schema<?> esquemaDoProblema() {
        return new ObjectSchema()
                .addProperty("type", new StringSchema().format("uri"))
                .addProperty("title", new StringSchema())
                .addProperty("status", new IntegerSchema())
                .addProperty("detail", new StringSchema())
                .addProperty("instance", new StringSchema().format("uri"))
                // regra: RN01 a RN15; só nos tipos de regra
                .addProperty("regra", new StringSchema())
                // erros: só em requisicao-invalida
                .addProperty("erros", new ArraySchema().items(
                        new ObjectSchema()
                                .addProperty("campo", new StringSchema())
                                .addProperty("mensagem", new StringSchema())))
                .addProperty("requestId", new StringSchema());   // Cap. 14
    }
}
