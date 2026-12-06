package br.com.player.obrigacoes.anexo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.obrigacao.Obrigacao;
import br.com.player.obrigacoes.obrigacao.ObrigacaoService;
import br.com.player.obrigacoes.obrigacao.StatusObrigacao;
import br.com.player.obrigacoes.shared.exception.ArmazenamentoException;
import br.com.player.obrigacoes.shared.exception.ArquivoInvalidoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.shared.exception.RegraNegocioException;
import br.com.player.obrigacoes.shared.storage.ArmazenamentoArquivos;
import br.com.player.obrigacoes.usuario.Usuario;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class AnexoServiceTest {

    @Mock
    private AnexoRepository repository;

    @Mock
    private ObrigacaoService obrigacaoService;

    @Mock
    private ArmazenamentoArquivos armazenamento;

    @InjectMocks
    private AnexoService service;

    private Obrigacao obrigacao;

    @BeforeEach
    void preparar() {
        Empresa empresa = new Empresa("Padaria Ltda", "11222333000181", null);
        Usuario responsavel = new Usuario("Maria Souza", "maria@escritorio.com");
        obrigacao = new Obrigacao("Entregar DCTF", null, LocalDate.of(2026, 12, 31), empresa, responsavel,
                LocalDate.of(2026, 1, 1));
    }

    private MockMultipartFile arquivo(String nome, String contentType, String conteudo) {
        return new MockMultipartFile("arquivo", nome, contentType, conteudo.getBytes());
    }

    @Test
    void enviarGravaOArquivoEOsMetadados() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), eq("nota.pdf"))).thenReturn("uuid-1.pdf");
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        Anexo anexo = service.enviar(5L, arquivo("nota.pdf", "application/pdf", "conteudo"));

        assertThat(anexo.getObrigacao()).isSameAs(obrigacao);
        assertThat(anexo.getNomeOriginal()).isEqualTo("nota.pdf");
        assertThat(anexo.getNomeArmazenado()).isEqualTo("uuid-1.pdf");
        assertThat(anexo.getContentType()).isEqualTo("application/pdf");
        assertThat(anexo.getTamanhoBytes()).isEqualTo(8L);
    }

    @Test
    void enviarPermiteVariosAnexosNaMesmaObrigacao() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenReturn("uuid-1", "uuid-2");
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        Anexo primeiro = service.enviar(5L, arquivo("a.pdf", "application/pdf", "a"));
        Anexo segundo = service.enviar(5L, arquivo("b.pdf", "application/pdf", "b"));

        assertThat(primeiro.getNomeArmazenado()).isNotEqualTo(segundo.getNomeArmazenado());
        assertThat(segundo.getObrigacao()).isSameAs(obrigacao);
    }

    @Test
    void enviarLimpaOCaminhoDoNomeOriginal() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenReturn("uuid-1.pdf");
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        Anexo anexo = service.enviar(5L, arquivo("C:\\docs\\..\\relatorio.pdf", "application/pdf", "x"));

        assertThat(anexo.getNomeOriginal()).isEqualTo("relatorio.pdf");
    }

    @Test
    void enviarUsaContentTypePadraoQuandoNaoInformado() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenReturn("uuid-1");
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        Anexo anexo = service.enviar(5L, arquivo("nota", null, "x"));

        assertThat(anexo.getContentType()).isEqualTo("application/octet-stream");
    }

    @Test
    void enviarUsaNomePadraoQuandoOriginalEstaEmBrancoOuSoTemCaminho() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenReturn("uuid-1");
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.enviar(5L, arquivo("   ", "text/plain", "x")).getNomeOriginal())
                .isEqualTo("arquivo");
        assertThat(service.enviar(5L, arquivo("pasta/", "text/plain", "x")).getNomeOriginal())
                .isEqualTo("arquivo");
        assertThat(service.enviar(5L, arquivo(null, "text/plain", "x")).getNomeOriginal())
                .isEqualTo("arquivo");
    }

    @Test
    void enviarCortaNomeEContentTypeNosLimitesDasColunas() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenReturn("uuid-1");
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        Anexo anexo = service.enviar(5L, arquivo("a".repeat(300) + ".pdf", "application/" + "x".repeat(200), "x"));

        assertThat(anexo.getNomeOriginal()).hasSize(255);
        assertThat(anexo.getContentType()).hasSize(150);
    }

    @Test
    void enviarUsaContentTypePadraoQuandoEstaEmBranco() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenReturn("uuid-1");
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        Anexo anexo = service.enviar(5L, arquivo("nota", " ", "x"));

        assertThat(anexo.getContentType()).isEqualTo("application/octet-stream");
    }

    @Test
    void enviarParaObrigacaoConcluidaLancaRegraDeNegocioSemGravarNada() {
        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);
        obrigacao.alterarStatus(StatusObrigacao.CONCLUIDA);
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);

        assertThatThrownBy(() -> service.enviar(5L, arquivo("recibo.pdf", "application/pdf", "x")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("concluída");

        verify(armazenamento, never()).salvar(any(), anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void enviarArquivoVazioLancaErroSemGravarNada() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);

        assertThatThrownBy(() -> service.enviar(5L, arquivo("vazio.pdf", "application/pdf", "")))
                .isInstanceOf(ArquivoInvalidoException.class);

        verify(armazenamento, never()).salvar(any(), anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void enviarParaObrigacaoInexistenteLancaNaoEncontradoSemGravarNada() {
        when(obrigacaoService.buscarPorId(99L)).thenThrow(new RecursoNaoEncontradoException("Obrigação", 99L));

        assertThatThrownBy(() -> service.enviar(99L, arquivo("nota.pdf", "application/pdf", "x")))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(armazenamento, never()).salvar(any(), anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void enviarRemoveOArquivoDoDiscoQuandoOBancoFalha() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenReturn("uuid-1.pdf");
        when(repository.save(any(Anexo.class))).thenThrow(new IllegalStateException("falha no banco"));

        assertThatThrownBy(() -> service.enviar(5L, arquivo("nota.pdf", "application/pdf", "x")))
                .isInstanceOf(IllegalStateException.class);

        verify(armazenamento).remover("uuid-1.pdf");
    }

    @Test
    void enviarGuardaOConteudoRecebidoNoArmazenamento() {
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(armazenamento.salvar(any(InputStream.class), anyString())).thenAnswer(inv -> {
            InputStream entrada = inv.getArgument(0);
            assertThat(new String(entrada.readAllBytes())).isEqualTo("conteudo");
            return "uuid-1";
        });
        when(repository.save(any(Anexo.class))).thenAnswer(inv -> inv.getArgument(0));

        service.enviar(5L, arquivo("nota.txt", "text/plain", "conteudo"));

        ArgumentCaptor<Anexo> captor = ArgumentCaptor.forClass(Anexo.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getNomeArmazenado()).isEqualTo("uuid-1");
    }

    @Test
    void listarDevolveOsAnexosDaObrigacao() {
        Anexo anexo = new Anexo(obrigacao, "nota.pdf", "uuid-1.pdf", "application/pdf", 10);
        when(obrigacaoService.buscarPorId(5L)).thenReturn(obrigacao);
        when(repository.findAllByObrigacaoIdOrderByIdAsc(5L)).thenReturn(List.of(anexo));

        assertThat(service.listar(5L)).containsExactly(anexo);
    }

    @Test
    void listarObrigacaoInexistenteLancaNaoEncontrado() {
        when(obrigacaoService.buscarPorId(99L)).thenThrow(new RecursoNaoEncontradoException("Obrigação", 99L));

        assertThatThrownBy(() -> service.listar(99L)).isInstanceOf(RecursoNaoEncontradoException.class);

        verify(repository, never()).findAllByObrigacaoIdOrderByIdAsc(any());
    }

    @Test
    void baixarDevolveMetadadosEConteudo() {
        Anexo anexo = new Anexo(obrigacao, "nota.pdf", "uuid-1.pdf", "application/pdf", 10);
        ByteArrayResource conteudo = new ByteArrayResource("conteudo".getBytes());
        when(repository.findByIdAndObrigacaoId(10L, 5L)).thenReturn(Optional.of(anexo));
        when(armazenamento.carregar("uuid-1.pdf")).thenReturn(conteudo);

        ArquivoAnexo resultado = service.baixar(5L, 10L);

        assertThat(resultado.anexo()).isSameAs(anexo);
        assertThat(resultado.conteudo()).isSameAs(conteudo);
    }

    @Test
    void baixarAnexoDeOutraObrigacaoLancaNaoEncontrado() {
        when(repository.findByIdAndObrigacaoId(10L, 6L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.baixar(6L, 10L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("10");

        verify(armazenamento, never()).carregar(any());
    }

    @Test
    void excluirRemoveORegistroEOArquivo() {
        Anexo anexo = new Anexo(obrigacao, "nota.pdf", "uuid-1.pdf", "application/pdf", 10);
        when(repository.findByIdAndObrigacaoId(10L, 5L)).thenReturn(Optional.of(anexo));

        service.excluir(5L, 10L);

        verify(repository).delete(anexo);
        verify(armazenamento).remover("uuid-1.pdf");
    }

    @Test
    void excluirPermiteObrigacaoEmAndamento() {
        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);
        Anexo anexo = new Anexo(obrigacao, "nota.pdf", "uuid-1.pdf", "application/pdf", 10);
        when(repository.findByIdAndObrigacaoId(10L, 5L)).thenReturn(Optional.of(anexo));

        service.excluir(5L, 10L);

        verify(repository).delete(anexo);
    }

    @Test
    void excluirAnexoDeOutraObrigacaoLancaNaoEncontradoSemRemoverNada() {
        when(repository.findByIdAndObrigacaoId(10L, 6L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.excluir(6L, 10L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("10");

        verify(repository, never()).delete(any());
        verify(armazenamento, never()).remover(anyString());
    }

    @Test
    void excluirAnexoDeObrigacaoConcluidaLancaRegraDeNegocioSemRemoverNada() {
        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);
        obrigacao.alterarStatus(StatusObrigacao.CONCLUIDA);
        Anexo anexo = new Anexo(obrigacao, "nota.pdf", "uuid-1.pdf", "application/pdf", 10);
        when(repository.findByIdAndObrigacaoId(10L, 5L)).thenReturn(Optional.of(anexo));

        assertThatThrownBy(() -> service.excluir(5L, 10L))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("concluída");

        verify(repository, never()).delete(any());
        verify(armazenamento, never()).remover(anyString());
    }

    @Test
    void excluirNaoFalhaQuandoORegistroFoiRemovidoMasOArquivoNao() {
        Anexo anexo = new Anexo(obrigacao, "nota.pdf", "uuid-1.pdf", "application/pdf", 10);
        when(repository.findByIdAndObrigacaoId(10L, 5L)).thenReturn(Optional.of(anexo));
        doThrow(new ArmazenamentoException("Falha ao remover o arquivo do armazenamento."))
                .when(armazenamento).remover("uuid-1.pdf");

        assertThatCode(() -> service.excluir(5L, 10L)).doesNotThrowAnyException();

        verify(repository).delete(anexo);
    }
}
