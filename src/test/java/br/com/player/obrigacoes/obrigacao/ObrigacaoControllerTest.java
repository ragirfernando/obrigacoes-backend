package br.com.player.obrigacoes.obrigacao;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoRequest;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.shared.exception.RegraNegocioException;
import br.com.player.obrigacoes.usuario.Usuario;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ObrigacaoController.class)
class ObrigacaoControllerTest {

    private static final String JSON_VALIDO = """
            {"titulo":"Entregar DCTF","descricao":"Declaração mensal","dataVencimento":"2026-12-31",
             "empresaId":1,"responsavelId":2}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ObrigacaoService service;

    private Obrigacao obrigacao(Long id) {
        Empresa empresa = new Empresa("Padaria Ltda", "11222333000181", null);
        ReflectionTestUtils.setField(empresa, "id", 1L);
        Usuario responsavel = new Usuario("Maria Souza", "maria@escritorio.com");
        ReflectionTestUtils.setField(responsavel, "id", 2L);
        Obrigacao obrigacao = new Obrigacao("Entregar DCTF", "Declaração mensal",
                LocalDate.of(2026, 12, 31), empresa, responsavel);
        ReflectionTestUtils.setField(obrigacao, "id", id);
        return obrigacao;
    }

    @Test
    void cadastrarRetorna201ComLocationECorpo() throws Exception {
        when(service.cadastrar(any(ObrigacaoRequest.class))).thenReturn(obrigacao(1L));

        mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/obrigacoes/1"))
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.empresa.id").value(1))
                .andExpect(jsonPath("$.empresa.razaoSocial").value("Padaria Ltda"))
                .andExpect(jsonPath("$.responsavel.nome").value("Maria Souza"));
    }

    @Test
    void cadastrarComDadosInvalidosRetorna400ComErrosPorCampo() throws Exception {
        String invalido = """
                {"titulo":"","dataVencimento":null}""";

        mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.titulo").exists())
                .andExpect(jsonPath("$.erros.dataVencimento").exists())
                .andExpect(jsonPath("$.erros.empresaId").exists())
                .andExpect(jsonPath("$.erros.responsavelId").exists());
    }

    @Test
    void cadastrarComEmpresaInexistenteRetorna404() throws Exception {
        when(service.cadastrar(any(ObrigacaoRequest.class)))
                .thenThrow(new RecursoNaoEncontradoException("Empresa", 1L));

        mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isNotFound());
    }

    @Test
    void cadastrarComEmpresaInativaRetorna422ComMensagemClara() throws Exception {
        when(service.cadastrar(any(ObrigacaoRequest.class)))
                .thenThrow(new RegraNegocioException("Empresa inativa não pode ser vinculada a uma obrigação."));

        mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Regra de negócio violada"))
                .andExpect(jsonPath("$.detail").value("Empresa inativa não pode ser vinculada a uma obrigação."))
                .andExpect(jsonPath("$.instance").value("/api/obrigacoes"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void listarRetornaAsObrigacoes() throws Exception {
        when(service.listar(null)).thenReturn(List.of(obrigacao(1L), obrigacao(2L)));

        mockMvc.perform(get("/api/obrigacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void listarComFiltroDeStatusRepassaOFiltroAoService() throws Exception {
        when(service.listar(StatusObrigacao.CONCLUIDA)).thenReturn(List.of());

        mockMvc.perform(get("/api/obrigacoes").param("status", "CONCLUIDA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listarComStatusInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/obrigacoes").param("status", "ARQUIVADA"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void buscarPorIdRetorna200() throws Exception {
        when(service.buscarPorId(1L)).thenReturn(obrigacao(1L));

        mockMvc.perform(get("/api/obrigacoes/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Entregar DCTF"));
    }

    @Test
    void buscarPorIdInexistenteRetorna404() throws Exception {
        when(service.buscarPorId(99L)).thenThrow(new RecursoNaoEncontradoException("Obrigação", 99L));

        mockMvc.perform(get("/api/obrigacoes/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void atualizarRetorna200() throws Exception {
        when(service.atualizar(eq(1L), any(ObrigacaoRequest.class))).thenReturn(obrigacao(1L));

        mockMvc.perform(put("/api/obrigacoes/1").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void atualizarObrigacaoConcluidaRetorna422() throws Exception {
        when(service.atualizar(eq(1L), any(ObrigacaoRequest.class)))
                .thenThrow(new RegraNegocioException("Obrigação concluída não pode ser editada."));

        mockMvc.perform(put("/api/obrigacoes/1").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Obrigação concluída não pode ser editada."));
    }

    @Test
    void alterarStatusRetorna200() throws Exception {
        Obrigacao emAndamento = obrigacao(1L);
        emAndamento.alterarStatus(StatusObrigacao.EM_ANDAMENTO);
        when(service.alterarStatus(1L, StatusObrigacao.EM_ANDAMENTO)).thenReturn(emAndamento);

        mockMvc.perform(patch("/api/obrigacoes/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"EM_ANDAMENTO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"));
    }

    @Test
    void alterarStatusComTransicaoInvalidaRetorna422ComMensagemClara() throws Exception {
        when(service.alterarStatus(1L, StatusObrigacao.CONCLUIDA)).thenThrow(
                new TransicaoStatusInvalidaException("Transição de status inválida: de Pendente para Concluída."));

        mockMvc.perform(patch("/api/obrigacoes/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONCLUIDA\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Regra de negócio violada"))
                .andExpect(jsonPath("$.detail").value("Transição de status inválida: de Pendente para Concluída."));
    }

    @Test
    void alterarStatusSemStatusRetorna400() throws Exception {
        mockMvc.perform(patch("/api/obrigacoes/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.status").exists());
    }

    @Test
    void alterarStatusComValorDesconhecidoRetorna400() throws Exception {
        mockMvc.perform(patch("/api/obrigacoes/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ARQUIVADA\"}"))
                .andExpect(status().isBadRequest());
    }
}
