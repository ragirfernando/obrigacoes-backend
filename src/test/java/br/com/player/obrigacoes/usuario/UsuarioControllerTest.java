package br.com.player.obrigacoes.usuario;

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

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.exception.ConflitoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.usuario.dto.UsuarioRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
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
    void listarRetornaTodosOsUsuarios() throws Exception {
        Usuario inativo = usuario(2L);
        inativo.inativar();
        when(service.listar(null)).thenReturn(List.of(usuario(1L), inativo));

        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].situacao").value("INATIVO"));
    }

    @Test
    void listarComFiltroDeSituacaoRepassaOFiltroAoService() throws Exception {
        when(service.listar(Situacao.ATIVO)).thenReturn(List.of(usuario(1L)));

        mockMvc.perform(get("/api/usuarios").param("situacao", "ATIVO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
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
