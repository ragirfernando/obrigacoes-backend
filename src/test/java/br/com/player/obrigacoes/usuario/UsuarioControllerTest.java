package br.com.player.obrigacoes.usuario;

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

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.exception.ConflitoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.usuario.dto.UsuarioFiltro;
import br.com.player.obrigacoes.usuario.dto.UsuarioRequest;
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
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UsuarioController.class)
class UsuarioControllerTest {

    private static final String JSON_VALIDO = """
            {"nome":"Maria Souza","email":"maria@escritorio.com"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UsuarioService service;

    private Usuario usuario(Long id) {
        Usuario usuario = new Usuario("Maria Souza", "maria@escritorio.com");
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    @Test
    void cadastrarRetorna201ComLocationECorpo() throws Exception {
        when(service.cadastrar(any(UsuarioRequest.class))).thenReturn(usuario(1L));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/usuarios/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.situacao").value("ATIVO"));
    }

    @Test
    void cadastrarComDadosInvalidosRetorna400ComErrosPorCampo() throws Exception {
        String invalido = """
                {"nome":"","email":"nao-e-email"}""";

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.nome").exists())
                .andExpect(jsonPath("$.erros.email").exists());
    }

    @Test
    void listarComSituacaoInvalidaRetorna400ListandoValoresAceitos() throws Exception {
        mockMvc.perform(get("/api/usuarios").param("situacao", "XYZ"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("Valores aceitos: ATIVO, INATIVO")));
    }

    @Test
    void cadastrarSemCorpoRetorna400() throws Exception {
        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"));
    }

    @Test
    void cadastrarSemCamposObrigatoriosRetorna400() throws Exception {
        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.nome").exists())
                .andExpect(jsonPath("$.erros.email").exists());
    }

    @Test
    void inativarUsuarioInexistenteRetorna404() throws Exception {
        when(service.inativar(9L)).thenThrow(new RecursoNaoEncontradoException("Usuário", 9L));

        mockMvc.perform(patch("/api/usuarios/9/inativar"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.instance").value("/api/usuarios/9/inativar"));
    }

    @Test
    void atualizarComEmailDeOutroUsuarioRetorna409() throws Exception {
        when(service.atualizar(eq(1L), any(UsuarioRequest.class)))
                .thenThrow(new ConflitoException("E-mail duplicado"));

        mockMvc.perform(put("/api/usuarios/1").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isConflict());
    }

    @Test
    void cadastrarComEmailDuplicadoRetorna409() throws Exception {
        when(service.cadastrar(any(UsuarioRequest.class))).thenThrow(new ConflitoException("E-mail duplicado"));

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("E-mail duplicado"));
    }

    @Test
    void listarRetornaPaginaComMetadadosEUsaPadroes() throws Exception {
        Usuario inativo = usuario(2L);
        inativo.inativar();
        when(service.listar(any(UsuarioFiltro.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(usuario(1L), inativo), PageRequest.of(0, 20), 2));

        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.conteudo[1].situacao").value("INATIVO"))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(1));

        verify(service).listar(UsuarioFiltro.semFiltro(), PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "id")));
    }

    @Test
    void listarRepassaTodosOsFiltrosEAPaginaAoService() throws Exception {
        when(service.listar(any(UsuarioFiltro.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(usuario(1L)), PageRequest.of(1, 1), 2));

        mockMvc.perform(get("/api/usuarios").param("situacao", "ATIVO").param("nome", "maria")
                        .param("email", "escritorio").param("criadoEmDe", "2026-01-01")
                        .param("criadoEmAte", "2026-12-31").param("pagina", "1").param("tamanho", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(1))
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(2));

        verify(service).listar(new UsuarioFiltro(Situacao.ATIVO, "maria", "escritorio",
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
                PageRequest.of(1, 1, Sort.by(Sort.Direction.ASC, "id")));
    }

    @Test
    void listarComApenasUmFiltroDeixaOsDemaisVazios() throws Exception {
        when(service.listar(any(UsuarioFiltro.class), any(Pageable.class))).thenReturn(Page.empty());

        mockMvc.perform(get("/api/usuarios").param("email", "maria@"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(0));

        ArgumentCaptor<UsuarioFiltro> captor = ArgumentCaptor.forClass(UsuarioFiltro.class);
        verify(service).listar(captor.capture(), any(Pageable.class));
        assertThat(captor.getValue()).isEqualTo(new UsuarioFiltro(null, null, "maria@", null, null));
    }

    @Test
    void listarComDataInicialDepoisDaFinalRetorna400() throws Exception {
        mockMvc.perform(get("/api/usuarios").param("criadoEmDe", "2026-02-01").param("criadoEmAte", "2026-01-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.erros.criadoEmAte")
                        .value("A data final do cadastro deve ser igual ou posterior à data inicial"))
                .andExpect(jsonPath("$.instance").value("/api/usuarios"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());

        verifyNoInteractions(service);
    }

    @Test
    void listarComDataEmFormatoInvalidoRetorna400() throws Exception {
        mockMvc.perform(get("/api/usuarios").param("criadoEmDe", "31/01/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Valor '31/01/2026' inválido para 'criadoEmDe'."));

        verifyNoInteractions(service);
    }

    @Test
    void listarComTamanhoAcimaDoMaximoRetorna400() throws Exception {
        mockMvc.perform(get("/api/usuarios").param("tamanho", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.tamanho").exists());

        verifyNoInteractions(service);
    }

    @Test
    void buscarPorIdRetorna200() throws Exception {
        when(service.buscarPorId(1L)).thenReturn(usuario(1L));

        mockMvc.perform(get("/api/usuarios/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Maria Souza"));
    }

    @Test
    void buscarPorIdInexistenteRetorna404() throws Exception {
        when(service.buscarPorId(99L)).thenThrow(new RecursoNaoEncontradoException("Usuário", 99L));

        mockMvc.perform(get("/api/usuarios/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void atualizarRetorna200() throws Exception {
        when(service.atualizar(eq(1L), any(UsuarioRequest.class))).thenReturn(usuario(1L));

        mockMvc.perform(put("/api/usuarios/1").contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void inativarRetorna200ComSituacaoInativo() throws Exception {
        Usuario inativo = usuario(1L);
        inativo.inativar();
        when(service.inativar(1L)).thenReturn(inativo);

        mockMvc.perform(patch("/api/usuarios/1/inativar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("INATIVO"));
    }

    @Test
    void ativarRetorna200ComSituacaoAtivo() throws Exception {
        when(service.ativar(1L)).thenReturn(usuario(1L));

        mockMvc.perform(patch("/api/usuarios/1/ativar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ATIVO"));
    }
}
