package com.livro.reservas.reserva;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;

import com.livro.reservas.reserva.validacao.DadosValidacaoReserva;
import com.livro.reservas.reserva.validacao.RegraValidacaoReserva;
import com.livro.reservas.sala.Sala;
import com.livro.reservas.sala.SalaService;
import com.livro.reservas.sala.validacao.RegraValidacaoPeriodo;
import com.livro.reservas.usuario.Usuario;

@Service
public class ReservaService {

    private final ReservaRepository reservas;
    private final SalaService salas;
    private final List<RegraValidacaoPeriodo> regrasDePeriodo;
    private final List<RegraValidacaoReserva> regrasDeReserva;

    ReservaService(ReservaRepository reservas, SalaService salas,
            List<RegraValidacaoPeriodo> regrasDePeriodo,
            List<RegraValidacaoReserva> regrasDeReserva) {
        this.reservas = reservas;
        this.salas = salas;
        this.regrasDePeriodo = regrasDePeriodo;
        this.regrasDeReserva = regrasDeReserva;
    }

    public Reserva criar(CriarReservaRequest pedido, Usuario solicitante) {
        Instant inicio = pedido.inicio().toInstant();
        Instant fim = pedido.fim().toInstant();

        regrasDePeriodo.forEach(regra -> regra.validar(inicio, fim));

        Sala sala = salas.buscar(pedido.salaId());

        DadosValidacaoReserva dados = new DadosValidacaoReserva(sala,
                inicio, fim, pedido.numeroParticipantes());
        regrasDeReserva.forEach(regra -> regra.validar(dados));

        Reserva nova = new Reserva(solicitante, sala, pedido.titulo(),
                inicio, fim, pedido.numeroParticipantes());
        return reservas.salvar(nova);
    }
}
