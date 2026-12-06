package br.com.player.obrigacoes.obrigacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoFiltro;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoRequest;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.shared.exception.RegraNegocioException;
import br.com.player.obrigacoes.shared.web.Paginacao;
import br.com.player.obrigacoes.usuario.Usuario;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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
                LocalDate.of(2026, 12, 31), empresa, responsavel, LocalDate.of(2026, 1, 1));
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
    void listarRetornaPaginaComMetadadosEUsaPadroes() throws Exception {
        when(service.listar(any(ObrigacaoFiltro.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(obrigacao(1L), obrigacao(2L)), PageRequest.of(0, 20), 2));

        mockMvc.perform(get("/api/obrigacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.conteudo[0].empresa.razaoSocial").value("Padaria Ltda"))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(1));

        verify(service).listar(ObrigacaoFiltro.semFiltro(),
                PageRequest.of(0, 20, Paginacao.ORDENACAO));
    }

    @Test
    void listarRepassaTodosOsFiltrosEAPaginaAoService() throws Exception {
        when(service.listar(any(ObrigacaoFiltro.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(4, 10), 0));

        mockMvc.perform(get("/api/obrigacoes").param("titulo", "dctf").param("descricao", "mensal")
                        .param("dataVencimentoDe", "2026-01-01").param("dataVencimentoAte", "2026-12-31")
                        .param("status", "CONCLUIDA").param("empresaId", "1").param("responsavelId", "2")
                        .param("criadoEmDe", "2026-02-01").param("criadoEmAte", "2026-03-31")
                        .param("pagina", "4").param("tamanho", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(0))
                .andExpect(jsonPath("$.totalElementos").value(0));

        verify(service).listar(new ObrigacaoFiltro("dctf", "mensal", LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 12, 31), StatusObrigacao.CONCLUIDA, 1L, 2L,
                        LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31)),
                PageRequest.of(4, 10, Paginacao.ORDENACAO));
    }

    @Test
    void listarComApenasUmFiltroDeixaOsDemaisVazios() throws Exception {
        when(service.listar(any(ObrigacaoFiltro.class), any(Pageable.class))).thenReturn(Page.empty());

        mockMvc.perform(get("/api/obrigacoes").param("empresaId", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(0));

        ArgumentCaptor<ObrigacaoFiltro> captor = ArgumentCaptor.forClass(ObrigacaoFiltro.class);
        verify(service).listar(captor.capture(), any(Pageable.class));
        assertThat(captor.getValue())
                .isEqualTo(new ObrigacaoFiltro(null, null, null, null, null, 7L, null, null, null));
    }

    @Test
    void listarComPeriodoDeVencimentoInvertidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/obrigacoes")
                        .param("dataVencimentoDe", "2026-02-01").param("dataVencimentoAte", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.dataVencimentoAte")
                        .value("A data final do vencimento deve ser igual ou posterior à data inicial"));

        verifyNoInteractions(service);
    }

    @Test
    void listarComPeriodoDeCadastroInvertidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/obrigacoes").param("criadoEmDe", "2026-02-01").param("criadoEmAte", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.criadoEmAte").exists());

        verifyNoInteractions(service);
    }

    @Test
    void listarComIdNaoNumericoRetorna400() throws Exception {
        mockMvc.perform(get("/api/obrigacoes").param("empresaId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("'empresaId'")));

        verifyNoInteractions(service);
    }

    @Test
    void listarComPaginaNegativaRetorna400() throws Exception {
        mockMvc.perform(get("/api/obrigacoes").param("pagina", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.pagina").exists());

        verifyNoInteractions(service);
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
    void historicoRetorna200ComAsMudancasEmOrdem() throws Exception {
        Obrigacao obrigacao = obrigacao(1L);
        when(service.historico(1L)).thenReturn(List.of(
                HistoricoStatus.criacao(obrigacao),
                HistoricoStatus.transicao(obrigacao, StatusObrigacao.PENDENTE, StatusObrigacao.EM_ANDAMENTO)));

        mockMvc.perform(get("/api/obrigacoes/1/historico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].statusAnterior").doesNotExist())
                .andExpect(jsonPath("$[0].statusNovo").value("PENDENTE"))
                .andExpect(jsonPath("$[1].statusAnterior").value("PENDENTE"))
                .andExpect(jsonPath("$[1].statusNovo").value("EM_ANDAMENTO"));
    }

    @Test
    void historicoDeObrigacaoInexistenteRetorna404() throws Exception {
        when(service.historico(99L)).thenThrow(new RecursoNaoEncontradoException("Obrigação", 99L));

        mockMvc.perform(get("/api/obrigacoes/99/historico"))
                .andExpect(status().isNotFound());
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
