package com.livro.reservas.config;

import static com.fasterxml.jackson.databind.cfg.CoercionAction.Fail;

import java.io.IOException;
import java.time.OffsetDateTime;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.type.LogicalType;
import com.fasterxml.jackson.datatype.jsr310.deser.InstantDeserializer;

@Configuration
class JacksonConfig {

    /** O que as propriedades spring.jackson.* não alcançam. */
    @Bean
    Jackson2ObjectMapperBuilderCustomizer entradaEstrita() {
        return builder -> builder
                .deserializerByType(OffsetDateTime.class,
                        new InstanteSomenteTexto())
                .postConfigurer(mapper -> mapper
                        .coercionConfigFor(LogicalType.Textual)
                        .setCoercion(CoercionInputShape.Integer, Fail)
                        .setCoercion(CoercionInputShape.Float, Fail)
                        .setCoercion(CoercionInputShape.Boolean, Fail));
    }

    /** Instante só como texto ISO-8601: "inicio": 1796648400 é recusado. */
    static class InstanteSomenteTexto
            extends StdDeserializer<OffsetDateTime> {

        InstanteSomenteTexto() {
            super(OffsetDateTime.class);
        }

        @Override
        public OffsetDateTime deserialize(JsonParser p,
                DeserializationContext ctx) throws IOException {
            if (!p.hasToken(JsonToken.VALUE_STRING)) {
                return (OffsetDateTime) ctx.handleUnexpectedToken(
                        OffsetDateTime.class, p);
            }
            return InstantDeserializer.OFFSET_DATE_TIME.deserialize(p, ctx);
        }
    }
}
