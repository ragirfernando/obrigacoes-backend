package br.com.player.obrigacoes.usuario;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.player.obrigacoes.shared.domain.Situacao;
import org.junit.jupiter.api.Test;

class UsuarioTest {

    private Usuario novoUsuario() {
        return new Usuario("Maria Souza", "maria@escritorio.com");
    }

    @Test
    void novoUsuarioNasceAtivo() {
        Usuario usuario = novoUsuario();

        assertThat(usuario.getSituacao()).isEqualTo(Situacao.ATIVO);
        assertThat(usuario.isAtivo()).isTrue();
    }

    @Test
    void inativarMudaSituacaoSemApagarDados() {
        Usuario usuario = novoUsuario();

        usuario.inativar();

        assertThat(usuario.getSituacao()).isEqualTo(Situacao.INATIVO);
        assertThat(usuario.isAtivo()).isFalse();
        assertThat(usuario.getNome()).isEqualTo("Maria Souza");
    }

    @Test
    void ativarReativaUsuarioInativo() {
        Usuario usuario = novoUsuario();
        usuario.inativar();

        usuario.ativar();

        assertThat(usuario.isAtivo()).isTrue();
    }

    @Test
    void atualizarAlteraOsDadosCadastraisSemMudarASituacao() {
        Usuario usuario = novoUsuario();
        usuario.inativar();

        usuario.atualizar("Maria Silva", "maria.silva@escritorio.com");

        assertThat(usuario.getNome()).isEqualTo("Maria Silva");
        assertThat(usuario.getEmail()).isEqualTo("maria.silva@escritorio.com");
        assertThat(usuario.isAtivo()).isFalse();
    }
}
