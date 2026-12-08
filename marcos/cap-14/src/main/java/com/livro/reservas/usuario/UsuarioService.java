package com.livro.reservas.usuario;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.exception.ConflitoException;
import com.livro.reservas.exception.Problema;
import com.livro.reservas.exception.RecursoNaoEncontradoException;
import com.livro.reservas.exception.RegraNegocioException;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final ConsultaReservasUsuario reservas;
    private final LimiteDeEsperaPorTrava limiteDeEspera;

    UsuarioService(UsuarioRepository usuarios, ConsultaReservasUsuario reservas,
            LimiteDeEsperaPorTrava limiteDeEspera) {
        this.usuarios = usuarios;
        this.reservas = reservas;
        this.limiteDeEspera = limiteDeEspera;
    }

    @Transactional
    public void alterarStatus(Long usuarioId,
            AlterarStatusUsuarioRequest pedido, Solicitante solicitante) {
        if (!pedido.ativo() && usuarioId.equals(solicitante.id())) {
            throw new RegraNegocioException(Problema.AUTODESATIVACAO,
                    "Um administrador não pode desativar a própria conta.");
        }
        limiteDeEspera.aplicar();
        if (pedido.ativo()) {
            buscarComBloqueio(usuarioId).ativar();       // sem restrição
            return;
        }
        List<Usuario> admins =
                usuarios.administradoresAtivosComBloqueio();   // em ordem de id
        Usuario alvo = buscarComBloqueio(usuarioId);
        if (admins.size() == 1 && admins.contains(alvo)) {
            throw new RegraNegocioException(Problema.ULTIMO_ADMINISTRADOR_ATIVO,
                    "O usuário " + usuarioId + " é o último administrador"
                    + " ativo.");
        }
        if (reservas.possuiReservasPendentes(usuarioId)) {
            throw new ConflitoException(Problema.USUARIO_COM_RESERVAS_PENDENTES,
                    "O usuário " + usuarioId + " tem reservas confirmadas"
                    + " que ainda não terminaram.");
        }
        alvo.desativar();
    }

    /** Referência sem consulta: dono de reserva nova e autor de cancelamento. */
    public Usuario referencia(Long usuarioId) {
        return usuarios.getReferenceById(usuarioId);
    }

    private Usuario buscarComBloqueio(Long usuarioId) {
        return usuarios.findByIdWithLock(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Usuário " + usuarioId + " não encontrado."));
    }
}
