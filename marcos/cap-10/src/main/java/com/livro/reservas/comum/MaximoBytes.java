package com.livro.reservas.comum;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/** Limita o texto em bytes UTF-8, e não em caracteres. */
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
@Constraint(validatedBy = MaximoBytes.Validador.class)
public @interface MaximoBytes {

    int value();
    String message() default "{com.livro.reservas.MaximoBytes.message}";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<MaximoBytes, String> {
        private int maximo;

        @Override
        public void initialize(MaximoBytes anotacao) {
            maximo = anotacao.value();
        }

        @Override
        public boolean isValid(String texto, ConstraintValidatorContext c) {
            return texto == null
                || texto.getBytes(StandardCharsets.UTF_8).length <= maximo;
        }
    }
}
