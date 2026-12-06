package br.com.player.obrigacoes.anexo;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.obrigacao.Obrigacao;
import br.com.player.obrigacoes.shared.exception.ArmazenamentoException;
import br.com.player.obrigacoes.shared.exception.ArquivoInvalidoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.shared.exception.RegraNegocioException;
import br.com.player.obrigacoes.usuario.Usuario;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@WebMvcTest(AnexoController.class)
class AnexoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnexoService service;

    private Anexo anexo(Long id) {
        Empresa empresa = new Empresa("Padaria Ltda", "11222333000181", null);
        Usuario responsavel = new Usuario("Maria Souza", "maria@escritorio.com");
        Obrigacao obrigacao = new Obrigacao("Entregar DCTF", null, LocalDate.of(2026, 12, 31),
                empresa, responsavel, LocalDate.of(2026, 1, 1));
        Anexo anexo = new Anexo(obrigacao, "relatório.pdf", "uuid-1.pdf", "application/pdf", 8);
        ReflectionTestUtils.setField(anexo, "id", id);
        return anexo;
    }

    private MockMultipartFile arquivo() {
        return new MockMultipartFile("arquivo", "relatório.pdf", "application/pdf", "conteudo".getBytes());
    }

    @Test
    void enviarRetorna201ComLocationEMetadados() throws Exception {
        when(service.enviar(any(Long.class), any())).thenReturn(anexo(10L));

        mockMvc.perform(multipart("/api/obrigacoes/5/anexos").file(arquivo()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/obrigacoes/5/anexos/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.obrigacaoId").value(5))
                .andExpect(jsonPath("$.nomeOriginal").value("relatório.pdf"))
                .andExpect(jsonPath("$.contentType").value("application/pdf"))
                .andExpect(jsonPath("$.tamanhoBytes").value(8))
                .andExpect(jsonPath("$.urlDownload").value("/api/obrigacoes/5/anexos/10/download"));
    }

    @Test
    void enviarSemAParteArquivoRetorna400() throws Exception {
        mockMvc.perform(multipart("/api/obrigacoes/5/anexos"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void enviarArquivoVazioRetorna400ComMensagem() throws Exception {
        when(service.enviar(any(Long.class), any()))
                .thenThrow(new ArquivoInvalidoException("O arquivo enviado está vazio."));

        mockMvc.perform(multipart("/api/obrigacoes/5/anexos").file(arquivo()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O arquivo enviado está vazio."));
    }

    @Test
    void enviarParaObrigacaoInexistenteRetorna404() throws Exception {
        when(service.enviar(any(Long.class), any()))
                .thenThrow(new RecursoNaoEncontradoException("Obrigação", 99L));

        mockMvc.perform(multipart("/api/obrigacoes/99/anexos").file(arquivo()))
                .andExpect(status().isNotFound());
    }

    @Test
    void enviarArquivoMaiorQueOLimiteRetorna413ComMensagemClara() throws Exception {
        when(service.enviar(any(Long.class), any())).thenThrow(new MaxUploadSizeExceededException(10L));

        mockMvc.perform(multipart("/api/obrigacoes/5/anexos").file(arquivo()))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("tamanho máximo")));
    }

    @Test
    void enviarComFalhaNoArmazenamentoRetorna500SemVazarDetalhes() throws Exception {
        when(service.enviar(any(Long.class), any()))
                .thenThrow(new ArmazenamentoException("/var/uploads/segredo: permissão negada"));

        mockMvc.perform(multipart("/api/obrigacoes/5/anexos").file(arquivo()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("/var/uploads"))));
    }

    @Test
    void listarRetornaOsAnexosDaObrigacao() throws Exception {
        when(service.listar(5L)).thenReturn(List.of(anexo(10L), anexo(11L)));

        mockMvc.perform(get("/api/obrigacoes/5/anexos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].urlDownload").value("/api/obrigacoes/5/anexos/11/download"));
    }

    @Test
    void listarObrigacaoInexistenteRetorna404() throws Exception {
        when(service.listar(99L)).thenThrow(new RecursoNaoEncontradoException("Obrigação", 99L));

        mockMvc.perform(get("/api/obrigacoes/99/anexos"))
                .andExpect(status().isNotFound());
    }

    @Test
    void baixarDevolveOArquivoComOsCabecalhosCorretos() throws Exception {
        when(service.baixar(5L, 10L)).thenReturn(
                new ArquivoAnexo(anexo(10L), new ByteArrayResource("conteudo".getBytes())));

        mockMvc.perform(get("/api/obrigacoes/5/anexos/10/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().longValue("Content-Length", 8))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment")))
                .andExpect(content().bytes("conteudo".getBytes()));
    }

    @Test
    void baixarComContentTypeInvalidoCaiParaOctetStream() throws Exception {
        Anexo comTipoQuebrado = new Anexo(anexo(10L).getObrigacao(), "dados.bin", "uuid-2.bin", "isto//nao-e-tipo", 8);
        ReflectionTestUtils.setField(comTipoQuebrado, "id", 10L);
        when(service.baixar(5L, 10L)).thenReturn(
                new ArquivoAnexo(comTipoQuebrado, new ByteArrayResource("conteudo".getBytes())));

        mockMvc.perform(get("/api/obrigacoes/5/anexos/10/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/octet-stream"));
    }

    @Test
    void baixarCodificaNomeComAcentosNoContentDisposition() throws Exception {
        when(service.baixar(5L, 10L)).thenReturn(
                new ArquivoAnexo(anexo(10L), new ByteArrayResource("conteudo".getBytes())));

        mockMvc.perform(get("/api/obrigacoes/5/anexos/10/download"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("filename*=UTF-8''relat%C3%B3rio.pdf")));
    }

    @Test
    void idNaoNumericoNoPathRetorna400() throws Exception {
        mockMvc.perform(get("/api/obrigacoes/abc/anexos"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"));
    }

    @Test
    void baixarAnexoInexistenteRetorna404() throws Exception {
        when(service.baixar(5L, 99L)).thenThrow(new RecursoNaoEncontradoException("Anexo", 99L));

        mockMvc.perform(get("/api/obrigacoes/5/anexos/99/download"))
                .andExpect(status().isNotFound());
    }

    @Test
    void enviarParaObrigacaoConcluidaRetorna422ComMensagem() throws Exception {
        when(service.enviar(any(Long.class), any()))
                .thenThrow(new RegraNegocioException("Obrigação concluída não pode ter anexos enviados ou excluídos."));

        mockMvc.perform(multipart("/api/obrigacoes/5/anexos").file(arquivo()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail")
                        .value("Obrigação concluída não pode ter anexos enviados ou excluídos."));
    }

    @Test
    void excluirRetorna204SemCorpo() throws Exception {
        mockMvc.perform(delete("/api/obrigacoes/5/anexos/10"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).excluir(5L, 10L);
    }

    @Test
    void excluirAnexoInexistenteRetorna404() throws Exception {
        doThrow(new RecursoNaoEncontradoException("Anexo", 99L)).when(service).excluir(5L, 99L);

        mockMvc.perform(delete("/api/obrigacoes/5/anexos/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void excluirAnexoDeObrigacaoConcluidaRetorna422ComMensagem() throws Exception {
        doThrow(new RegraNegocioException("Obrigação concluída não pode ter anexos enviados ou excluídos."))
                .when(service).excluir(5L, 10L);

        mockMvc.perform(delete("/api/obrigacoes/5/anexos/10"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail")
                        .value("Obrigação concluída não pode ter anexos enviados ou excluídos."));
    }
}
