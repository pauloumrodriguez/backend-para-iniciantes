package com.livro.reservas.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.livro.reservas.comum.LimiteDeEsperaPorTrava;
import com.livro.reservas.exception.Problema;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    static final Solicitante BRUNO =
            new Solicitante(5L, PapelUsuario.ROLE_ADMIN);
    static final AlterarStatusUsuarioRequest DESATIVAR =
            new AlterarStatusUsuarioRequest(false);

    @Mock UsuarioRepository usuarios;
    @Mock ConsultaReservasUsuario reservas;
    @Mock LimiteDeEsperaPorTrava limiteDeEspera;
    @InjectMocks UsuarioService servico;

    @Test
    void autodesativacaoRecusadaSemTocarNoBanco() {
        assertThatThrownBy(() -> servico.alterarStatus(5L, DESATIVAR, BRUNO))
                .extracting("problema").isEqualTo(Problema.AUTODESATIVACAO);

        verifyNoInteractions(usuarios, limiteDeEspera, reservas);
    }

    @Test
    void travaOsAdministradoresAntesDoAlvo() {
        Usuario admin1 = usuario(1L, PapelUsuario.ROLE_ADMIN);
        Usuario carlos = usuario(3L, PapelUsuario.ROLE_USER);
        when(usuarios.administradoresAtivosComBloqueio())
                .thenReturn(List.of(admin1,
                        usuario(5L, PapelUsuario.ROLE_ADMIN)));
        when(usuarios.findByIdWithLock(3L)).thenReturn(Optional.of(carlos));

        servico.alterarStatus(3L, DESATIVAR, BRUNO);

        InOrder ordem = inOrder(limiteDeEspera, usuarios);
        ordem.verify(limiteDeEspera).aplicar();
        ordem.verify(usuarios).administradoresAtivosComBloqueio();
        ordem.verify(usuarios).findByIdWithLock(3L);
        assertThat(carlos.isAtivo()).isFalse();
    }

    /** O estado que a segunda transação enxerga depois da primeira. */
    @Test
    void ultimoAdministradorAtivoRecusado() {
        Usuario admin1 = usuario(1L, PapelUsuario.ROLE_ADMIN);
        when(usuarios.administradoresAtivosComBloqueio())
                .thenReturn(List.of(admin1));
        when(usuarios.findByIdWithLock(1L)).thenReturn(Optional.of(admin1));

        assertThatThrownBy(() -> servico.alterarStatus(1L, DESATIVAR, BRUNO))
                .extracting("problema")
                .isEqualTo(Problema.ULTIMO_ADMINISTRADOR_ATIVO);
        assertThat(admin1.isAtivo()).isTrue();
    }

    @Test
    void reservasPendentesImpedemADesativacao() {
        Usuario carlos = usuario(3L, PapelUsuario.ROLE_USER);
        when(usuarios.administradoresAtivosComBloqueio()).thenReturn(List.of(
                usuario(1L, PapelUsuario.ROLE_ADMIN),
                usuario(5L, PapelUsuario.ROLE_ADMIN)));
        when(usuarios.findByIdWithLock(3L)).thenReturn(Optional.of(carlos));
        when(reservas.possuiReservasPendentes(3L)).thenReturn(true);

        assertThatThrownBy(() -> servico.alterarStatus(3L, DESATIVAR, BRUNO))
                .extracting("problema")
                .isEqualTo(Problema.USUARIO_COM_RESERVAS_PENDENTES);
        assertThat(carlos.isAtivo()).isTrue();
    }

    static Usuario usuario(Long id, PapelUsuario papel) {
        Usuario u = new Usuario("Usuário " + id, id + "@empresa.example",
                "hash");
        ReflectionTestUtils.setField(u, "id", id);
        ReflectionTestUtils.setField(u, "papel", papel);
        return u;
    }
}
