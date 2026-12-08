package com.livro.reservas.reserva;

import static com.livro.reservas.testes.CenarioDeTeste.CEDRO;
import static com.livro.reservas.testes.CenarioDeTeste.RAFAEL;
import static com.livro.reservas.testes.CenarioDeTeste.sp;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

import com.livro.reservas.exception.ExcecaoDominio;
import com.livro.reservas.testes.CenarioDeTeste;
import com.livro.reservas.testes.TesteDeIntegracao;

/** A RN07 no banco de verdade: Cedro, segunda 07/12, 10h às 11h. */
@TesteDeIntegracao
class ConflitoDeHorarioTest {

    @Autowired CenarioDeTeste cenario;
    @Autowired ReservaService servico;

    @BeforeEach
    void elenco() {
        cenario.elencoDoLivro();          // reserva 42 de Marina
    }

    @ParameterizedTest(name = "{0} às {1}: {2}")
    @CsvSource({
            "09:00, 10:00, criada",                 // encostada antes
            "11:00, 12:00, criada",                 // encostada depois
            "10:30, 11:30, CONFLITO_DE_HORARIO",    // sobreposição parcial
            "09:30, 10:01, CONFLITO_DE_HORARIO",    // um minuto basta
            "09:00, 12:00, CONFLITO_DE_HORARIO"})   // contém a 42
    void intervalosSemiabertos(String inicio, String fim, String desfecho) {
        var pedido = new CriarReservaRequest(CEDRO, "Entrevista",
                sp("2026-12-07T" + inicio), sp("2026-12-07T" + fim), 3);

        assertThat(tentar(pedido)).isEqualTo(desfecho);
    }

    /** "criada" ou o nome do problema que recusou o pedido. */
    private String tentar(CriarReservaRequest pedido) {
        try {
            servico.criar(pedido, RAFAEL);
            return "criada";
        } catch (ExcecaoDominio e) {
            return e.getProblema().name();
        }
    }
}
