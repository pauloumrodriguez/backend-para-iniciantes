package com.livro.reservas.sala;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.exception.Problema;

@ExtendWith(MockitoExtension.class)
class SalaServiceTest {

    @Mock SalaRepository salas;
    @Mock ConsultaOcupacaoSala ocupacao;
    @Mock LimiteDeEsperaPorTrava limiteDeEspera;

    SalaService servico;
    Sala cedro = new Sala("Sala Cedro", 10, "Bloco A", null);

    @BeforeEach
    void montar() {
        servico = new SalaService(salas, ocupacao, List.of(), limiteDeEspera,
                ZoneId.of("America/Sao_Paulo"));
        when(salas.findByIdWithLock(3L)).thenReturn(Optional.of(cedro));
    }

    @Test
    void reducaoAbaixoDeUmaReservaFuturaRecusadaPelaRn14() {
        when(ocupacao.maiorNumeroParticipantesPendentes(3L)).thenReturn(10);

        assertThatThrownBy(() -> servico.atualizar(3L,
                new AtualizarSalaRequest("Sala Cedro", 8, "Bloco A", null)))
                .extracting("problema")
                .isEqualTo(Problema.REDUCAO_DE_CAPACIDADE_RECUSADA);
        assertThat(cedro.getCapacidade()).isEqualTo(10);
    }

    @Test
    void desativacaoComReservaPendenteRecusadaPelaRn11() {
        when(ocupacao.possuiReservasPendentes(3L)).thenReturn(true);

        assertThatThrownBy(() -> servico.alterarStatus(3L,
                new AlterarStatusSalaRequest(false)))
                .extracting("problema")
                .isEqualTo(Problema.SALA_COM_RESERVAS_PENDENTES);
        assertThat(cedro.isAtiva()).isTrue();
    }
}
