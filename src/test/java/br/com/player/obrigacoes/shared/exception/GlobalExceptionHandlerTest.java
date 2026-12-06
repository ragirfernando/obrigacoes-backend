package br.com.player.obrigacoes.shared.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Garante que toda resposta de erro segue o mesmo padrão: ProblemDetail com título, detalhe, instance e timestamp. */
@WebMvcTest(ErroTesteController.class)
@Import(GlobalExceptionHandler.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    private ResultActions padrao(ResultActions resultado, int status, String titulo, String instance)
            throws Exception {
        return resultado
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.title").value(titulo))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").value(instance))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void validacaoDoCorpoRetorna400ComErrosPorCampo() throws Exception {
        ResultActions resultado = mockMvc.perform(post("/teste-erros/corpo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"\"}"));

        padrao(resultado, 400, "Requisição inválida", "/teste-erros/corpo")
                .andExpect(jsonPath("$.detail").value("Dados inválidos na requisição."))
                .andExpect(jsonPath("$.erros.nome").value("O nome é obrigatório"));
    }

    @Test
    void validacaoDeParametroRetorna400ComErros() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/pagina").param("numero", "0")),
                400, "Requisição inválida", "/teste-erros/pagina")
                .andExpect(jsonPath("$.erros.numero").value("A página deve ser maior que zero"));
    }

    @Test
    void jsonMalFormadoRetorna400() throws Exception {
        padrao(mockMvc.perform(post("/teste-erros/corpo")
                        .contentType(MediaType.APPLICATION_JSON).content("{nome: ")),
                400, "Requisição inválida", "/teste-erros/corpo")
                .andExpect(jsonPath("$.detail").value(not(containsString("Failed"))));
    }

    @Test
    void corpoAusenteRetorna400() throws Exception {
        padrao(mockMvc.perform(post("/teste-erros/corpo").contentType(MediaType.APPLICATION_JSON)),
                400, "Requisição inválida", "/teste-erros/corpo")
                .andExpect(jsonPath("$.detail").value("Corpo da requisição ausente ou mal formatado."));
    }

    @Test
    void enumInvalidoNoCorpoListaOsValoresAceitos() throws Exception {
        padrao(mockMvc.perform(post("/teste-erros/corpo").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"x\",\"cor\":\"ROXO\"}")),
                400, "Requisição inválida", "/teste-erros/corpo")
                .andExpect(jsonPath("$.detail").value(
                        "Valor 'ROXO' inválido para 'cor'. Valores aceitos: AZUL, VERDE."));
    }

    @Test
    void tipoInvalidoNoPathRetorna400ComMensagemClara() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/abc")),
                400, "Requisição inválida", "/teste-erros/abc")
                .andExpect(jsonPath("$.detail").value("Valor 'abc' inválido para 'id'."));
    }

    @Test
    void enumInvalidoNoParametroListaOsValoresAceitos() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/filtro").param("cor", "ROXO")),
                400, "Requisição inválida", "/teste-erros/filtro")
                .andExpect(jsonPath("$.detail").value(
                        "Valor 'ROXO' inválido para 'cor'. Valores aceitos: AZUL, VERDE."));
    }

    @Test
    void parametroObrigatorioAusenteRetorna400() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/filtro")),
                400, "Requisição inválida", "/teste-erros/filtro")
                .andExpect(jsonPath("$.detail").value("Parâmetro obrigatório 'cor' não informado."));
    }

    @Test
    void recursoNaoEncontradoRetorna404() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/nao-encontrado")),
                404, "Recurso não encontrado", "/teste-erros/nao-encontrado")
                .andExpect(jsonPath("$.detail").value("Empresa não encontrado(a) com id 7"));
    }

    @Test
    void rotaInexistenteRetorna404() throws Exception {
        padrao(mockMvc.perform(get("/rota/que/nao/existe")),
                404, "Recurso não encontrado", "/rota/que/nao/existe")
                .andExpect(jsonPath("$.detail").value("Recurso não encontrado: /rota/que/nao/existe"));
    }

    @Test
    void metodoNaoSuportadoRetorna405ListandoOsMetodosAceitos() throws Exception {
        padrao(mockMvc.perform(delete("/teste-erros/somente-patch")),
                405, "Método não permitido", "/teste-erros/somente-patch")
                .andExpect(jsonPath("$.detail").value(
                        startsWith("Método DELETE não é suportado para este recurso. Métodos aceitos:")))
                .andExpect(jsonPath("$.detail").value(containsString("PATCH")));
    }

    @Test
    void tipoDeConteudoNaoSuportadoRetorna415() throws Exception {
        padrao(mockMvc.perform(post("/teste-erros/corpo")
                        .contentType(MediaType.TEXT_PLAIN).content("texto")),
                415, "Tipo de conteúdo não suportado", "/teste-erros/corpo")
                .andExpect(jsonPath("$.detail").value(startsWith("Tipo de conteúdo 'text/plain")))
                .andExpect(jsonPath("$.detail").value(containsString("Tipos aceitos: application/json")));
    }

    @Test
    void conflitoRetorna409() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/conflito")),
                409, "Conflito", "/teste-erros/conflito")
                .andExpect(jsonPath("$.detail").value("CNPJ já cadastrado"));
    }

    @Test
    void campoInvalidoRetorna400ComOCampoNoMapaDeErros() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/campo")),
                400, "Requisição inválida", "/teste-erros/campo")
                .andExpect(jsonPath("$.erros.dataVencimento").value("Campo inválido"));
    }

    @Test
    void regraDeNegocioRetorna422() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/regra")),
                422, "Regra de negócio violada", "/teste-erros/regra")
                .andExpect(jsonPath("$.detail").value("Regra violada"));
    }

    @Test
    void jsonMalFormadoTemMensagemGenerica() throws Exception {
        padrao(mockMvc.perform(post("/teste-erros/corpo")
                        .contentType(MediaType.APPLICATION_JSON).content("{nome: ")),
                400, "Requisição inválida", "/teste-erros/corpo")
                .andExpect(jsonPath("$.detail").value(
                        "O corpo da requisição não é um JSON válido ou possui campos com tipo incorreto."));
    }

    @Test
    void campoComTipoIncorretoNoCorpoRetorna400() throws Exception {
        padrao(mockMvc.perform(post("/teste-erros/corpo")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":[\"a\",\"b\"]}")),
                400, "Requisição inválida", "/teste-erros/corpo")
                .andExpect(jsonPath("$.detail").value(
                        "O corpo da requisição não é um JSON válido ou possui campos com tipo incorreto."));
    }

    @Test
    void violacaoDeIntegridadeRetorna409SemVazarSql() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/integridade")),
                409, "Conflito", "/teste-erros/integridade")
                .andExpect(jsonPath("$.detail").value(
                        "Violação de integridade: já existe um registro com os mesmos dados únicos."))
                .andExpect(content().string(not(containsString("uk_empresa_cnpj"))));
    }

    @Test
    void arquivoInvalidoRetorna400() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/arquivo-invalido")),
                400, "Requisição inválida", "/teste-erros/arquivo-invalido")
                .andExpect(jsonPath("$.detail").value("O arquivo enviado está vazio."));
    }

    @Test
    void falhaDeArmazenamentoRetorna500SemVazarCaminhos() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/armazenamento")),
                500, "Erro interno", "/teste-erros/armazenamento")
                .andExpect(jsonPath("$.detail").value(
                        "Não foi possível processar o arquivo. Tente novamente mais tarde."))
                .andExpect(content().string(not(containsString("/var/uploads"))));
    }

    @Test
    void erroInesperadoRetorna500SemVazarDetalhesInternos() throws Exception {
        padrao(mockMvc.perform(get("/teste-erros/inesperado")),
                500, "Erro interno", "/teste-erros/inesperado")
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado. Tente novamente mais tarde."))
                .andExpect(content().string(not(containsString("segredo123"))));
    }
}
