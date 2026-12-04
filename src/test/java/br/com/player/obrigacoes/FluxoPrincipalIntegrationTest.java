package br.com.player.obrigacoes;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Teste de integração do fluxo principal, de ponta a ponta: HTTP (MockMvc) → controllers → services → JPA → MySQL
 * real (Testcontainers) com o schema criado pelo Flyway. Cada teste usa dados próprios (CNPJ e e-mail únicos), então
 * não depende da ordem de execução nem de limpeza do banco.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FluxoPrincipalIntegrationTest {

    @TempDir
    static Path diretorioUploads;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registry) {
        registry.add("app.storage.upload-dir", () -> diretorioUploads.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    // ---------- fluxo principal ----------

    @Test
    void fluxoCompletoCriaEmpresaUsuarioObrigacaoEAvancaOStatus() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());

        ResultActions criada = mockMvc.perform(post("/api/obrigacoes")
                        .contentType(MediaType.APPLICATION_JSON).content(obrigacaoJson(empresaId, usuarioId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.empresa.id").value(empresaId))
                .andExpect(jsonPath("$.responsavel.id").value(usuarioId));
        long obrigacaoId = idDe(criada);
        criada.andExpect(header().string("Location", "/api/obrigacoes/" + obrigacaoId));

        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"));
        alterarStatus(obrigacaoId, "CONCLUIDA").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"));

        // Leitura em nova requisição: valida o carregamento de empresa/responsável com open-in-view desligado.
        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.titulo").value("Entregar DCTF"))
                .andExpect(jsonPath("$.empresa.razaoSocial").value("Padaria Ltda"))
                .andExpect(jsonPath("$.responsavel.nome").value("Maria Souza"));
    }

    @Test
    void listagemFiltraObrigacoesPorStatus() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        long pendente = criarObrigacao(empresaId, usuarioId);
        long emAndamento = criarObrigacao(empresaId, usuarioId);
        alterarStatus(emAndamento, "EM_ANDAMENTO").andExpect(status().isOk());

        mockMvc.perform(get("/api/obrigacoes").param("status", "PENDENTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem((int) pendente)));
        mockMvc.perform(get("/api/obrigacoes").param("status", "EM_ANDAMENTO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem((int) emAndamento)));
    }

    // ---------- regras de status garantidas pelo backend ----------

    @Test
    void naoPermitePularEtapaDoFluxo() throws Exception {
        long obrigacaoId = criarObrigacaoNova();

        alterarStatus(obrigacaoId, "CONCLUIDA")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Regra de negócio violada"))
                .andExpect(jsonPath("$.detail").value(containsString("Transição de status inválida")))
                .andExpect(jsonPath("$.instance").value("/api/obrigacoes/" + obrigacaoId + "/status"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId))
                .andExpect(jsonPath("$.status").value("PENDENTE"));
    }

    @Test
    void naoPermiteRetornarParaEstadoAnterior() throws Exception {
        long obrigacaoId = criarObrigacaoNova();
        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isOk());

        alterarStatus(obrigacaoId, "PENDENTE").andExpect(status().isUnprocessableContent());
        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isUnprocessableContent());
    }

    @Test
    void obrigacaoConcluidaNaoPodeSerAlteradaNemEditada() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        long obrigacaoId = criarObrigacao(empresaId, usuarioId);
        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isOk());
        alterarStatus(obrigacaoId, "CONCLUIDA").andExpect(status().isOk());

        alterarStatus(obrigacaoId, "CONCLUIDA")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Obrigação concluída não pode ter o status alterado."));
        alterarStatus(obrigacaoId, "PENDENTE").andExpect(status().isUnprocessableContent());

        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId)
                        .contentType(MediaType.APPLICATION_JSON).content(obrigacaoJson(empresaId, usuarioId)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Obrigação concluída não pode ser editada."));
    }

    @Test
    void obrigacaoEmAbertoPodeSerEditada() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        long obrigacaoId = criarObrigacao(empresaId, usuarioId);

        String alterada = """
                {"titulo":"Entregar SPED","descricao":"Novo prazo","dataVencimento":"2027-01-15",
                 "empresaId":%d,"responsavelId":%d}""".formatted(empresaId, usuarioId);
        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId)
                        .contentType(MediaType.APPLICATION_JSON).content(alterada))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Entregar SPED"))
                .andExpect(jsonPath("$.dataVencimento").value("2027-01-15"))
                .andExpect(jsonPath("$.status").value("PENDENTE"));
    }

    // ---------- registros inativos ----------

    @Test
    void usuarioInativoNaoPodeReceberNovasObrigacoesMasContinuaConsultavel() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        mockMvc.perform(patch("/api/usuarios/" + usuarioId + "/inativar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("INATIVO"));

        mockMvc.perform(post("/api/obrigacoes")
                        .contentType(MediaType.APPLICATION_JSON).content(obrigacaoJson(empresaId, usuarioId)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Regra de negócio violada"));

        mockMvc.perform(get("/api/usuarios/" + usuarioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("INATIVO"));
    }

    @Test
    void empresaInativaNaoPodeReceberNovasObrigacoesMasContinuaConsultavel() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        mockMvc.perform(patch("/api/empresas/" + empresaId + "/inativar")).andExpect(status().isOk());

        mockMvc.perform(post("/api/obrigacoes")
                        .contentType(MediaType.APPLICATION_JSON).content(obrigacaoJson(empresaId, usuarioId)))
                .andExpect(status().isUnprocessableContent());

        mockMvc.perform(get("/api/empresas/" + empresaId)).andExpect(status().isOk());
        mockMvc.perform(get("/api/empresas").param("situacao", "INATIVO"))
                .andExpect(jsonPath("$[*].id").value(hasItem((int) empresaId)));
    }

    @Test
    void reativarEmpresaEUsuarioLiberaNovasObrigacoes() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        mockMvc.perform(patch("/api/empresas/" + empresaId + "/inativar")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/empresas/" + empresaId + "/ativar")).andExpect(status().isOk());

        mockMvc.perform(post("/api/obrigacoes")
                        .contentType(MediaType.APPLICATION_JSON).content(obrigacaoJson(empresaId, usuarioId)))
                .andExpect(status().isCreated());
    }

    // ---------- conflitos e validações (constraint real do banco) ----------

    @Test
    void cnpjDuplicadoRetorna409MesmoComMascaraDiferente() throws Exception {
        String cnpj = cnpjValido();
        criarEmpresa(cnpj);

        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content(empresaJson(mascarar(cnpj))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito"))
                .andExpect(jsonPath("$.instance").value("/api/empresas"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void emailDeUsuarioDuplicadoRetorna409IgnorandoMaiusculas() throws Exception {
        String email = emailUnico();
        criarUsuario(email);

        mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outra Pessoa\",\"email\":\"" + email.toUpperCase() + "\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void atualizarEmpresaComCnpjDeOutraRetorna409() throws Exception {
        long primeira = criarEmpresa(cnpjValido());
        String cnpjDaSegunda = cnpjValido();
        criarEmpresa(cnpjDaSegunda);

        mockMvc.perform(put("/api/empresas/" + primeira).contentType(MediaType.APPLICATION_JSON)
                        .content(empresaJson(cnpjDaSegunda)))
                .andExpect(status().isConflict());
    }

    @Test
    void atualizarEmpresaMantendoOProprioCnpjFunciona() throws Exception {
        String cnpj = cnpjValido();
        long id = criarEmpresa(cnpj);

        mockMvc.perform(put("/api/empresas/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razaoSocial\":\"Padaria Nova\",\"cnpj\":\"" + mascarar(cnpj) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.razaoSocial").value("Padaria Nova"))
                .andExpect(jsonPath("$.cnpj").value(cnpj));
    }

    @Test
    void dadosInvalidosRetornam400ComErrosPorCampo() throws Exception {
        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razaoSocial\":\"\",\"cnpj\":\"11111111111111\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.razaoSocial").exists())
                .andExpect(jsonPath("$.erros.cnpj").exists());
    }

    @Test
    void obrigacaoComEmpresaOuResponsavelInexistenteRetorna404() throws Exception {
        long usuarioId = criarUsuario(emailUnico());

        mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(obrigacaoJson(999_999_999L, usuarioId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"));
    }

    @Test
    void buscarObrigacaoInexistenteRetorna404ComCorpoPadronizado() throws Exception {
        mockMvc.perform(get("/api/obrigacoes/999999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.instance").value("/api/obrigacoes/999999999"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    // ---------- anexos ----------

    @Test
    void anexoEnviadoPodeSerListadoEBaixadoComOMesmoConteudo() throws Exception {
        long obrigacaoId = criarObrigacaoNova();
        byte[] conteudo = "conteúdo do comprovante".getBytes(StandardCharsets.UTF_8);

        ResultActions enviado = mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                        .file(new MockMultipartFile("arquivo", "comprovante.txt", "text/plain", conteudo)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nomeOriginal").value("comprovante.txt"))
                .andExpect(jsonPath("$.obrigacaoId").value(obrigacaoId))
                .andExpect(jsonPath("$.tamanhoBytes").value(conteudo.length));
        long anexoId = idDe(enviado);

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(anexoId));

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos/" + anexoId + "/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", startsWith("attachment")))
                .andExpect(header().string("Content-Type", startsWith("text/plain")))
                .andExpect(content().bytes(conteudo));
    }

    @Test
    void obrigacaoPodeTerMultiplosAnexos() throws Exception {
        long obrigacaoId = criarObrigacaoNova();

        for (String nome : new String[] {"a.txt", "b.txt", "c.txt"}) {
            mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                            .file(new MockMultipartFile("arquivo", nome, "text/plain", nome.getBytes())))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos"))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].nomeOriginal").value("a.txt"))
                .andExpect(jsonPath("$[2].nomeOriginal").value("c.txt"));
    }

    @Test
    void anexoNaoPodeSerBaixadoPorOutraObrigacao() throws Exception {
        long dona = criarObrigacaoNova();
        long outra = criarObrigacaoNova();
        long anexoId = idDe(mockMvc.perform(multipart("/api/obrigacoes/" + dona + "/anexos")
                .file(new MockMultipartFile("arquivo", "x.txt", "text/plain", "x".getBytes()))));

        mockMvc.perform(get("/api/obrigacoes/" + outra + "/anexos/" + anexoId + "/download"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anexoParaObrigacaoInexistenteRetorna404() throws Exception {
        mockMvc.perform(multipart("/api/obrigacoes/999999999/anexos")
                        .file(new MockMultipartFile("arquivo", "x.txt", "text/plain", "x".getBytes())))
                .andExpect(status().isNotFound());
    }

    @Test
    void anexoVazioRetorna400() throws Exception {
        long obrigacaoId = criarObrigacaoNova();

        mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                        .file(new MockMultipartFile("arquivo", "vazio.txt", "text/plain", new byte[0])))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O arquivo enviado está vazio."));
    }

    @Test
    void anexosPodemSerAdicionadosAObrigacaoConcluida() throws Exception {
        long obrigacaoId = criarObrigacaoNova();
        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isOk());
        alterarStatus(obrigacaoId, "CONCLUIDA").andExpect(status().isOk());

        mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                        .file(new MockMultipartFile("arquivo", "recibo.txt", "text/plain", "ok".getBytes())))
                .andExpect(status().isCreated());
    }

    // ---------- apoio ----------

    private long criarObrigacaoNova() throws Exception {
        return criarObrigacao(criarEmpresa(cnpjValido()), criarUsuario(emailUnico()));
    }

    private long criarEmpresa(String cnpj) throws Exception {
        return idDe(mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content(empresaJson(cnpj)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("ATIVO")));
    }

    private long criarUsuario(String email) throws Exception {
        return idDe(mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Souza\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("ATIVO")));
    }

    private long criarObrigacao(long empresaId, long usuarioId) throws Exception {
        return idDe(mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(obrigacaoJson(empresaId, usuarioId)))
                .andExpect(status().isCreated()));
    }

    private ResultActions alterarStatus(long obrigacaoId, String status) throws Exception {
        return mockMvc.perform(patch("/api/obrigacoes/" + obrigacaoId + "/status")
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"));
    }

    private static long idDe(ResultActions resultado) throws Exception {
        String corpo = resultado.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(corpo, "$.id")).longValue();
    }

    private static String empresaJson(String cnpj) {
        return "{\"razaoSocial\":\"Padaria Ltda\",\"cnpj\":\"" + cnpj + "\"}";
    }

    private static String obrigacaoJson(long empresaId, long usuarioId) {
        return """
                {"titulo":"Entregar DCTF","descricao":"Declaração mensal","dataVencimento":"2026-12-31",
                 "empresaId":%d,"responsavelId":%d}""".formatted(empresaId, usuarioId);
    }

    private static String emailUnico() {
        return "usuario-" + UUID.randomUUID() + "@escritorio.com";
    }

    /** Gera um CNPJ com dígitos verificadores válidos (8 dígitos aleatórios + filial 0001 + 2 dígitos). */
    private static String cnpjValido() {
        int[] digitos = new int[14];
        for (int i = 0; i < 8; i++) {
            digitos[i] = ThreadLocalRandom.current().nextInt(10);
        }
        digitos[8] = 0;
        digitos[9] = 0;
        digitos[10] = 0;
        digitos[11] = 1;
        digitos[12] = digitoVerificador(digitos, 12);
        digitos[13] = digitoVerificador(digitos, 13);
        StringBuilder cnpj = new StringBuilder();
        for (int digito : digitos) {
            cnpj.append(digito);
        }
        return cnpj.toString();
    }

    private static int digitoVerificador(int[] digitos, int quantidade) {
        int peso = quantidade - 7;
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += digitos[i] * peso;
            peso = peso == 2 ? 9 : peso - 1;
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private static String mascarar(String cnpj) {
        return cnpj.substring(0, 2) + "." + cnpj.substring(2, 5) + "." + cnpj.substring(5, 8) + "/"
                + cnpj.substring(8, 12) + "-" + cnpj.substring(12);
    }
}
