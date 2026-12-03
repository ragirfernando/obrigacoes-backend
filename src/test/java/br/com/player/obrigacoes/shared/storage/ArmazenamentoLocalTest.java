package br.com.player.obrigacoes.shared.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.player.obrigacoes.shared.exception.ArmazenamentoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

class ArmazenamentoLocalTest {

    @TempDir
    Path diretorio;

    private ArmazenamentoLocal armazenamento;

    @BeforeEach
    void preparar() {
        armazenamento = new ArmazenamentoLocal(diretorio.toString());
    }

    private ByteArrayInputStream conteudo(String texto) {
        return new ByteArrayInputStream(texto.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void criaODiretorioQuandoNaoExiste() {
        Path novo = diretorio.resolve("subpasta/uploads");

        new ArmazenamentoLocal(novo.toString());

        assertThat(novo).isDirectory();
    }

    @Test
    void salvarGravaOArquivoComNomeUuidEMesmaExtensao() throws IOException {
        String nome = armazenamento.salvar(conteudo("conteudo"), "Relatório Final.PDF");

        assertThat(nome).matches("[0-9a-f-]{36}\\.pdf");
        assertThat(Files.readString(diretorio.resolve(nome))).isEqualTo("conteudo");
    }

    @Test
    void salvarNaoUsaONomeEnviadoPeloClienteNoCaminho() {
        String nome = armazenamento.salvar(conteudo("x"), "../../etc/passwd");

        assertThat(nome).doesNotContain("..").doesNotContain("passwd");
        assertThat(diretorio.resolve(nome)).exists();
    }

    @Test
    void salvarIgnoraExtensaoSuspeita() {
        assertThat(armazenamento.salvar(conteudo("x"), "arquivo.p/df")).doesNotContain(".");
        assertThat(armazenamento.salvar(conteudo("x"), "arquivo.extensaomuitolonga")).doesNotContain(".");
        assertThat(armazenamento.salvar(conteudo("x"), "semextensao")).doesNotContain(".");
        assertThat(armazenamento.salvar(conteudo("x"), null)).doesNotContain(".");
    }

    @Test
    void salvarDoisArquivosComOMesmoNomeGeraNomesDiferentes() {
        String primeiro = armazenamento.salvar(conteudo("a"), "nota.pdf");
        String segundo = armazenamento.salvar(conteudo("b"), "nota.pdf");

        assertThat(primeiro).isNotEqualTo(segundo);
    }

    @Test
    void carregarDevolveOConteudoGravado() throws IOException {
        String nome = armazenamento.salvar(conteudo("ola mundo"), "nota.txt");

        Resource recurso = armazenamento.carregar(nome);

        assertThat(recurso.getContentAsString(StandardCharsets.UTF_8)).isEqualTo("ola mundo");
    }

    @Test
    void carregarArquivoInexistenteLancaNaoEncontrado() {
        assertThatThrownBy(() -> armazenamento.carregar("nao-existe.pdf"))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void removerApagaOArquivo() {
        String nome = armazenamento.salvar(conteudo("x"), "nota.txt");

        armazenamento.remover(nome);

        assertThat(diretorio.resolve(nome)).doesNotExist();
    }

    @Test
    void removerArquivoInexistenteNaoFalha() {
        armazenamento.remover("nao-existe.pdf");
    }

    @Test
    void recusaCaminhosForaDoDiretorioDeUploads() {
        assertThatThrownBy(() -> armazenamento.carregar("../segredo.txt"))
                .isInstanceOf(ArmazenamentoException.class);
        assertThatThrownBy(() -> armazenamento.remover("../segredo.txt"))
                .isInstanceOf(ArmazenamentoException.class);
        assertThatThrownBy(() -> armazenamento.carregar("subpasta/../../segredo.txt"))
                .isInstanceOf(ArmazenamentoException.class);
    }

    @Test
    void recusaOProprioDiretorioRaiz() {
        assertThatThrownBy(() -> armazenamento.remover("."))
                .isInstanceOf(ArmazenamentoException.class);
    }
}
