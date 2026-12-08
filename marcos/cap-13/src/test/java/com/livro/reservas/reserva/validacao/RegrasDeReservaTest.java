package com.livro.reservas.reserva.validacao;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.sala.Sala;

class RegrasDeReservaTest {

    private static final Instant INICIO = Instant.parse("2026-12-08T17:00:00Z");
    private static final Instant FIM = Instant.parse("2026-12-08T18:00:00Z");

    @Test
    void salaInativaRecusadaPelaRn06() {
        Sala jacaranda = sala(4L, 6);
        jacaranda.desativar();

        assertThatThrownBy(() -> new ValidacaoSalaAtivaStrategy()
                .validar(new DadosValidacaoReserva(jacaranda, INICIO, FIM, 4,
                        null)))
                .isInstanceOf(ExcecaoDominio.class)
                .extracting("problema").isEqualTo(Problema.SALA_INATIVA);
    }

    @Test
    void lotacaoNoLimiteAceitaEUmAMaisRecusadaPelaRn13() {
        var regra = new ValidacaoCapacidadeSalaStrategy();
        Sala jacaranda = sala(4L, 6);

        assertThatCode(() -> regra.validar(
                new DadosValidacaoReserva(jacaranda, INICIO, FIM, 6, null)))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> regra.validar(
                new DadosValidacaoReserva(jacaranda, INICIO, FIM, 7, null)))
                .extracting("problema")
                .isEqualTo(Problema.CAPACIDADE_EXCEDIDA);
    }

    /** Entidade de verdade; o id, gerado pelo banco, é posto à mão. */
    static Sala sala(Long id, int capacidade) {
        Sala sala = new Sala("Sala " + id, capacidade, "Bloco A", null);
        ReflectionTestUtils.setField(sala, "id", id);
        return sala;
    }
}
