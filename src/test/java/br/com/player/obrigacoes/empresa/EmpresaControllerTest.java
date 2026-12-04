package br.com.player.obrigacoes.empresa;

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

import br.com.player.obrigacoes.empresa.dto.EmpresaFiltro;
import br.com.player.obrigacoes.empresa.dto.EmpresaRequest;
import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.exception.ConflitoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EmpresaController.class)
class EmpresaControllerTest {

    private static final String JSON_VALIDO = """
            {"razaoSocial":"Padaria Ltda","cnpj":"11.222.333/0001-81","email":"contato@padaria.com"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmpresaService service;

    private Empresa empresa(Long id) {
        Empresa empresa = new Empresa("Padaria Ltda", "11222333000181", "contato@padaria.com");
        ReflectionTestUtils.setField(empresa, "id", id);
        return empresa;
    }

    @Test
    void cadastrarRetorna201ComLocationECorpo() throws Exception {
        when(service.cadastrar(any(EmpresaRequest.class))).thenReturn(empresa(1L));

        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/empresas/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.cnpj").value("11222333000181"))
                .andExpect(jsonPath("$.situacao").value("ATIVO"));
    }

    @Test
    void cadastrarComDadosInvalidosRetorna400ComErrosPorCampo() throws Exception {
        String invalido = """
                {"razaoSocial":"","cnpj":"123","email":"nao-e-email"}""";

        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.erros.razaoSocial").exists())
                .andExpect(jsonPath("$.erros.cnpj").exists())
                .andExpect(jsonPath("$.erros.email").exists());
    }

    @Test
    void cadastrarComCnpjDuplicadoRetorna409() throws Exception {
        when(service.cadastrar(any(EmpresaRequest.class))).thenThrow(new ConflitoException("CNPJ duplicado"));

        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("CNPJ duplicado"));
    }

    @Test
    void listarRetornaPaginaComMetadadosEUsaPadroes() throws Exception {
        Empresa inativa = empresa(2L);
        inativa.inativar();
        when(service.listar(any(EmpresaFiltro.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(empresa(1L), inativa), PageRequest.of(0, 20), 2));

        mockMvc.perform(get("/api/empresas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.conteudo[1].situacao").value("INATIVO"))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(1));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(service).listar(eq(EmpresaFiltro.semFiltro()), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    void listarRepassaTodosOsFiltrosEAPaginaAoService() throws Exception {
        when(service.listar(any(EmpresaFiltro.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 11));

        mockMvc.perform(get("/api/empresas").param("razaoSocial", "padaria").param("email", "contato")
                        .param("cnpj", "11.222").param("situacao", "INATIVO")
                        .param("criadoEmDe", "2026-01-01").param("criadoEmAte", "2026-12-31")
                        .param("pagina", "2").param("tamanho", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(0))
                .andExpect(jsonPath("$.pagina").value(2))
                .andExpect(jsonPath("$.tamanho").value(5))
                .andExpect(jsonPath("$.totalElementos").value(11))
                .andExpect(jsonPath("$.totalPaginas").value(3));

        verify(service).listar(new EmpresaFiltro("padaria", "contato", "11.222", Situacao.INATIVO,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
                PageRequest.of(2, 5, Sort.by(Sort.Direction.ASC, "id")));
    }

    @Test
    void listarComApenasUmFiltroDeixaOsDemaisVazios() throws Exception {
        when(service.listar(any(EmpresaFiltro.class), any(Pageable.class))).thenReturn(Page.empty());

        mockMvc.perform(get("/api/empresas").param("razaoSocial", "PADARIA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(0));

        ArgumentCaptor<EmpresaFiltro> captor = ArgumentCaptor.forClass(EmpresaFiltro.class);
        verify(service).listar(captor.capture(), any(Pageable.class));
        assertThat(captor.getValue()).isEqualTo(new EmpresaFiltro("PADARIA", null, null, null, null, null));
    }

    @Test
    void listarComDataInicialDepoisDaFinalRetorna400() throws Exception {
        mockMvc.perform(get("/api/empresas").param("criadoEmDe", "2026-02-01").param("criadoEmAte", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.erros.criadoEmAte")
                        .value("A data final do cadastro deve ser igual ou posterior à data inicial"))
                .andExpect(jsonPath("$.instance").value("/api/empresas"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());

        verifyNoInteractions(service);
    }

    @Test
    void listarComDataEmFormatoInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/empresas").param("criadoEmAte", "31/01/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valor '31/01/2026' inválido para 'criadoEmAte'."));

        verifyNoInteractions(service);
    }

    @Test
    void listarComPaginaNegativaRetorna400() throws Exception {
        mockMvc.perform(get("/api/empresas").param("pagina", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.pagina").value("A página deve ser maior ou igual a zero"));

        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "101"})
    void listarComTamanhoForaDoLimiteRetorna400(String tamanho) throws Exception {
        mockMvc.perform(get("/api/empresas").param("tamanho", tamanho))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.tamanho").value("O tamanho da página deve estar entre 1 e 100"));

        verifyNoInteractions(service);
    }

    @Test
    void listarComSituacaoInvalidaRetorna400ListandoValoresAceitos() throws Exception {
        mockMvc.perform(get("/api/empresas").param("situacao", "XYZ"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("Valores aceitos: ATIVO, INATIVO")));
    }

    @Test
    void cadastrarSemCorpoRetorna400() throws Exception {
        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"));
    }

    @Test
    void cadastrarComRazaoSocialMaiorQue150CaracteresRetorna400() throws Exception {
        String longo = "{\"razaoSocial\":\"" + "A".repeat(151) + "\",\"cnpj\":\"11222333000181\"}";

        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON).content(longo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.razaoSocial").exists());
    }

    @Test
    void ativarEmpresaInexistenteRetorna404() throws Exception {
        when(service.ativar(9L)).thenThrow(new RecursoNaoEncontradoException("Empresa", 9L));

        mockMvc.perform(patch("/api/empresas/9/ativar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.instance").value("/api/empresas/9/ativar"));
    }

    @Test
    void inativarEmpresaInexistenteRetorna404() throws Exception {
        when(service.inativar(9L)).thenThrow(new RecursoNaoEncontradoException("Empresa", 9L));

        mockMvc.perform(patch("/api/empresas/9/inativar"))
                .andExpect(status().isNotFound());
    }

    @Test
    void atualizarComCnpjDeOutraEmpresaRetorna409() throws Exception {
        when(service.atualizar(eq(1L), any(EmpresaRequest.class)))
                .thenThrow(new ConflitoException("CNPJ duplicado"));

        mockMvc.perform(put("/api/empresas/1").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isConflict());
    }

    @Test
    void metodoNaoSuportadoRetorna405() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/empresas/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.title").value("Método não permitido"));
    }

    @Test
    void buscarPorIdRetorna200() throws Exception {
        when(service.buscarPorId(1L)).thenReturn(empresa(1L));

        mockMvc.perform(get("/api/empresas/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razaoSocial").value("Padaria Ltda"));
    }

    @Test
    void buscarPorIdInexistenteRetorna404() throws Exception {
        when(service.buscarPorId(99L)).thenThrow(new RecursoNaoEncontradoException("Empresa", 99L));

        mockMvc.perform(get("/api/empresas/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"))
                .andExpect(jsonPath("$.instance").value("/api/empresas/99"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void atualizarRetorna200() throws Exception {
        when(service.atualizar(eq(1L), any(EmpresaRequest.class))).thenReturn(empresa(1L));

        mockMvc.perform(put("/api/empresas/1").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void atualizarInexistenteRetorna404() throws Exception {
        when(service.atualizar(eq(9L), any(EmpresaRequest.class)))
                .thenThrow(new RecursoNaoEncontradoException("Empresa", 9L));

        mockMvc.perform(put("/api/empresas/9").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isNotFound());
    }

    @Test
    void inativarRetorna200ComSituacaoInativo() throws Exception {
        Empresa inativa = empresa(1L);
        inativa.inativar();
        when(service.inativar(1L)).thenReturn(inativa);

        mockMvc.perform(patch("/api/empresas/1/inativar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("INATIVO"));
    }

    @Test
    void ativarRetorna200ComSituacaoAtivo() throws Exception {
        when(service.ativar(1L)).thenReturn(empresa(1L));

        mockMvc.perform(patch("/api/empresas/1/ativar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ATIVO"));
    }
}
