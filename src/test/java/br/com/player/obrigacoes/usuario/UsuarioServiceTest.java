package br.com.player.obrigacoes.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.exception.ConflitoException;
import br.com.player.obrigacoes.shared.exception.FiltroInvalidoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.usuario.dto.UsuarioFiltro;
import br.com.player.obrigacoes.usuario.dto.UsuarioRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repository;

    @InjectMocks
    private UsuarioService service;

    private Usuario usuarioExistente() {
        return new Usuario("Maria Souza", "maria@escritorio.com");
    }

    @Test
    void cadastrarNormalizaEmailEPersiste() {
        when(repository.existsByEmail("maria@escritorio.com")).thenReturn(false);
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario salvo = service.cadastrar(new UsuarioRequest("  Maria Souza ", "  Maria@Escritorio.COM "));

        assertThat(salvo.getNome()).isEqualTo("Maria Souza");
        assertThat(salvo.getEmail()).isEqualTo("maria@escritorio.com");
        assertThat(salvo.isAtivo()).isTrue();
    }

    @Test
    void cadastrarComEmailDuplicadoLancaConflito() {
        when(repository.existsByEmail("maria@escritorio.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(new UsuarioRequest("Maria", "MARIA@escritorio.com")))
                .isInstanceOf(ConflitoException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void listarSemFiltroConsultaComSpecificationNaPaginaPedida() {
        Usuario inativo = usuarioExistente();
        inativo.inativar();
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(usuarioExistente(), inativo)));

        Page<Usuario> resultado = service.listar(UsuarioFiltro.semFiltro(), pageable);

        assertThat(resultado.getContent()).extracting(Usuario::getSituacao)
                .containsExactly(Situacao.ATIVO, Situacao.INATIVO);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listarComFiltrosRepassaAPaginaInformada() {
        Usuario inativo = usuarioExistente();
        inativo.inativar();
        Pageable pageable = PageRequest.of(1, 10);
        when(repository.findAll(any(Specification.class), eq(pageable))).thenReturn(new PageImpl<>(List.of(inativo)));
        UsuarioFiltro filtro = new UsuarioFiltro(Situacao.INATIVO, "maria", "escritorio",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        assertThat(service.listar(filtro, pageable).getContent()).containsExactly(inativo);
    }

    @Test
    void filtroComDataInicialDepoisDaFinalLancaFiltroInvalido() {
        assertThatThrownBy(() -> new UsuarioFiltro(null, null, null,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 31)))
                .isInstanceOf(FiltroInvalidoException.class)
                .extracting("campo").isEqualTo("criadoEmAte");
    }

    @Test
    void buscarPorIdInexistenteLancaNaoEncontrado() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorId(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("99");
    }

    @Test
    void atualizarAlteraOsDadosDoUsuario() {
        Usuario usuario = usuarioExistente();
        when(repository.findById(1L)).thenReturn(Optional.of(usuario));
        when(repository.existsByEmailAndIdNot("maria.silva@escritorio.com", 1L)).thenReturn(false);

        Usuario atualizado = service.atualizar(1L,
                new UsuarioRequest("Maria Silva", "Maria.Silva@escritorio.com"));

        assertThat(atualizado.getNome()).isEqualTo("Maria Silva");
        assertThat(atualizado.getEmail()).isEqualTo("maria.silva@escritorio.com");
    }

    @Test
    void atualizarComEmailDeOutroUsuarioLancaConflito() {
        Usuario usuario = usuarioExistente();
        when(repository.findById(1L)).thenReturn(Optional.of(usuario));
        when(repository.existsByEmailAndIdNot("outro@escritorio.com", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(1L, new UsuarioRequest("Maria", "outro@escritorio.com")))
                .isInstanceOf(ConflitoException.class);

        assertThat(usuario.getEmail()).isEqualTo("maria@escritorio.com");
    }

    @Test
    void inativarMudaASituacaoSemExcluirORegistro() {
        Usuario usuario = usuarioExistente();
        when(repository.findById(1L)).thenReturn(Optional.of(usuario));

        Usuario resultado = service.inativar(1L);

        assertThat(resultado.getSituacao()).isEqualTo(Situacao.INATIVO);
        verify(repository, never()).delete(any(Usuario.class));
        verify(repository, never()).deleteById(any());
    }

    @Test
    void ativarReativaUsuarioInativo() {
        Usuario usuario = usuarioExistente();
        usuario.inativar();
        when(repository.findById(1L)).thenReturn(Optional.of(usuario));

        assertThat(service.ativar(1L).getSituacao()).isEqualTo(Situacao.ATIVO);
    }

    @Test
    void ativarUsuarioInexistenteLancaNaoEncontrado() {
        when(repository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ativar(5L)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
