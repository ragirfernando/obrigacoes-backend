package br.com.player.obrigacoes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.player.obrigacoes.shared.persistence.Criterios;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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

    /** Relógio fixo: os testes usam vencimentos de 2026 e 2027 e não podem quebrar conforme o calendário avança. */
    @TestConfiguration
    static class RelogioFixoConfig {

        @Bean
        @Primary
        Clock relogioDosTestes() {
            return Clock.fixed(Instant.parse("2026-01-01T15:00:00Z"), Criterios.FUSO);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

        primeiraPagina("/api/obrigacoes", "status", "PENDENTE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[*].id").value(hasItem((int) pendente)));
        primeiraPagina("/api/obrigacoes", "status", "EM_ANDAMENTO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[*].id").value(hasItem((int) emAndamento)));
    }

    // ---------- paginação ----------

    @Test
    void listagemPaginaOsRegistrosDoMaisRecenteParaOMaisAntigo() throws Exception {
        long primeiro = criarUsuario(emailUnico());
        long segundo = criarUsuario(emailUnico());
        long terceiro = criarUsuario(emailUnico());

        String paginaZero = mockMvc.perform(get("/api/usuarios").param("tamanho", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        long total = ((Number) JsonPath.read(paginaZero, "$.totalElementos")).longValue();
        int totalPaginas = JsonPath.read(paginaZero, "$.totalPaginas");
        assertThat(total).isGreaterThanOrEqualTo(3);
        assertThat(totalPaginas).isEqualTo((int) ((total + 1) / 2));

        // Os três recém-criados são os mais recentes: o último cadastrado abre a primeira página.
        List<Integer> ids = JsonPath.read(paginaZero, "$.conteudo[*].id");
        assertThat(ids).containsExactly((int) terceiro, (int) segundo);

        String paginaUm = mockMvc.perform(get("/api/usuarios").param("tamanho", "2").param("pagina", "1"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Integer> idsPaginaUm = JsonPath.read(paginaUm, "$.conteudo[*].id");
        assertThat(idsPaginaUm.get(0)).isEqualTo((int) primeiro);

        mockMvc.perform(get("/api/usuarios").param("tamanho", "2").param("pagina", String.valueOf(totalPaginas)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo.length()").value(0));
    }

    // ---------- filtros combináveis de usuários ----------

    @Test
    void usuariosPodemSerFiltradosPorQualquerCombinacaoDeCampos() throws Exception {
        String token = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long ana = criarUsuario("Ana " + token + " Lima", token + "-ana@escritorio.com");
        long bruno = criarUsuario("Bruno " + token, token + "-bruno@escritorio.com");
        mockMvc.perform(patch("/api/usuarios/" + bruno + "/inativar")).andExpect(status().isOk());

        // nome: contém, sem diferenciar maiúsculas
        listarUsuarios("nome", token.toUpperCase())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) bruno, (int) ana)));
        listarUsuarios("nome", "ANA " + token)
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) ana)));

        // email: contém
        listarUsuarios("email", token + "-bruno")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) bruno)));

        // situação combinada com nome
        listarUsuarios("nome", token, "situacao", "INATIVO")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) bruno)));
        listarUsuarios("nome", token, "situacao", "ATIVO")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) ana)));

        // período de cadastro (datas no fuso America/Sao_Paulo, ambas inclusivas)
        LocalDate hoje = LocalDate.now(Criterios.FUSO);
        listarUsuarios("nome", token, "criadoEmDe", hoje.toString(), "criadoEmAte", hoje.toString())
                .andExpect(jsonPath("$.totalElementos").value(2));
        listarUsuarios("nome", token, "criadoEmAte", hoje.minusDays(1).toString())
                .andExpect(jsonPath("$.totalElementos").value(0));
        listarUsuarios("nome", token, "criadoEmDe", hoje.plusDays(1).toString())
                .andExpect(jsonPath("$.totalElementos").value(0));

        // todos os filtros juntos
        listarUsuarios("nome", "bruno", "email", token, "situacao", "INATIVO",
                "criadoEmDe", hoje.toString(), "criadoEmAte", hoje.toString())
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) bruno)));

        // "_" digitado é literal, não curinga do LIKE
        listarUsuarios("nome", token.substring(0, 4) + "_" + token.substring(5))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void filtroDeUsuariosComPeriodoInvertidoRetorna400() throws Exception {
        listarUsuarios("criadoEmDe", "2026-02-01", "criadoEmAte", "2026-01-31")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.criadoEmAte").exists());
    }

    // ---------- filtros combináveis de empresas ----------

    @Test
    void empresasPodemSerFiltradasPorQualquerCombinacaoDeCampos() throws Exception {
        String token = tokenUnico();
        String cnpjPadaria = cnpjValido();
        long padaria = criarEmpresa("Padaria " + token + " Ltda", cnpjPadaria, token + "-padaria@contabil.com");
        long mercado = criarEmpresa("Mercado " + token, cnpjValido(), token + "-mercado@contabil.com");
        mockMvc.perform(patch("/api/empresas/" + mercado + "/inativar")).andExpect(status().isOk());

        // razão social: contém, sem diferenciar maiúsculas
        listar("/api/empresas", "razaoSocial", token.toUpperCase())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) mercado, (int) padaria)));
        listar("/api/empresas", "razaoSocial", "PADARIA " + token)
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) padaria)));

        // e-mail: contém, sem diferenciar maiúsculas
        listar("/api/empresas", "email", token.toUpperCase() + "-MERCADO")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) mercado)));

        // CNPJ: com ou sem máscara, inteiro ou parcial; sem nenhum dígito o filtro é ignorado
        listar("/api/empresas", "razaoSocial", token, "cnpj", mascarar(cnpjPadaria))
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) padaria)));
        listar("/api/empresas", "razaoSocial", token, "cnpj", cnpjPadaria.substring(0, 8))
                .andExpect(jsonPath("$.conteudo[*].id").value(hasItem((int) padaria)));
        listar("/api/empresas", "razaoSocial", token, "cnpj", "./-")
                .andExpect(jsonPath("$.totalElementos").value(2));

        // situação combinada com razão social
        listar("/api/empresas", "razaoSocial", token, "situacao", "INATIVO")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) mercado)));
        listar("/api/empresas", "razaoSocial", token, "situacao", "ATIVO")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) padaria)));

        // período de cadastro (datas no fuso America/Sao_Paulo, ambas inclusivas)
        LocalDate hoje = LocalDate.now(Criterios.FUSO);
        listar("/api/empresas", "razaoSocial", token, "criadoEmDe", hoje.toString(), "criadoEmAte", hoje.toString())
                .andExpect(jsonPath("$.totalElementos").value(2));
        listar("/api/empresas", "razaoSocial", token, "criadoEmAte", hoje.minusDays(1).toString())
                .andExpect(jsonPath("$.totalElementos").value(0));
        listar("/api/empresas", "razaoSocial", token, "criadoEmDe", hoje.plusDays(1).toString())
                .andExpect(jsonPath("$.totalElementos").value(0));

        // todos os filtros juntos
        listar("/api/empresas", "razaoSocial", "mercado", "email", token, "cnpj", "0",
                "situacao", "INATIVO", "criadoEmDe", hoje.toString(), "criadoEmAte", hoje.toString())
                .andExpect(jsonPath("$.conteudo[*].id").value(hasItem((int) mercado)));

        // "_" digitado é literal, não curinga do LIKE
        listar("/api/empresas", "razaoSocial", token.substring(0, 4) + "_" + token.substring(5))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void filtroDeEmpresasComPeriodoInvertidoRetorna400() throws Exception {
        listar("/api/empresas", "criadoEmDe", "2026-02-01", "criadoEmAte", "2026-01-31")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.criadoEmAte").exists());
    }

    // ---------- filtros combináveis de obrigações ----------

    @Test
    void obrigacoesPodemSerFiltradasPorQualquerCombinacaoDeCampos() throws Exception {
        String token = tokenUnico();
        long empresa1 = criarEmpresa(cnpjValido());
        long empresa2 = criarEmpresa(cnpjValido());
        long usuario1 = criarUsuario(emailUnico());
        long usuario2 = criarUsuario(emailUnico());
        long dctf = criarObrigacao("Entregar DCTF " + token, "Declaração MENSAL " + token,
                "2027-03-10", empresa1, usuario1);
        long sped = criarObrigacao("Enviar SPED " + token, "Escrituração anual " + token,
                "2027-06-20", empresa2, usuario2);
        alterarStatus(sped, "EM_ANDAMENTO").andExpect(status().isOk());

        // título e descrição: contém, sem diferenciar maiúsculas
        listar("/api/obrigacoes", "titulo", token.toUpperCase())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) sped, (int) dctf)));
        listar("/api/obrigacoes", "titulo", "DCTF " + token)
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) dctf)));
        listar("/api/obrigacoes", "descricao", "mensal " + token)
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) dctf)));
        listar("/api/obrigacoes", "titulo", token, "descricao", "ANUAL")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) sped)));

        // período de vencimento (ambas as datas inclusivas)
        listar("/api/obrigacoes", "titulo", token, "dataVencimentoDe", "2027-04-01")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) sped)));
        listar("/api/obrigacoes", "titulo", token, "dataVencimentoAte", "2027-03-31")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) dctf)));
        listar("/api/obrigacoes", "titulo", token, "dataVencimentoDe", "2027-03-10",
                "dataVencimentoAte", "2027-03-10")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) dctf)));

        // status, empresa e responsável
        listar("/api/obrigacoes", "titulo", token, "status", "EM_ANDAMENTO")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) sped)));
        listar("/api/obrigacoes", "titulo", token, "status", "PENDENTE")
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) dctf)));
        listar("/api/obrigacoes", "empresaId", String.valueOf(empresa1))
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) dctf)))
                .andExpect(jsonPath("$.conteudo[0].empresa.razaoSocial").value("Padaria Ltda"))
                .andExpect(jsonPath("$.conteudo[0].responsavel.nome").value("Maria Souza"));
        listar("/api/obrigacoes", "responsavelId", String.valueOf(usuario2))
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) sped)));
        listar("/api/obrigacoes", "empresaId", String.valueOf(empresa1), "responsavelId", String.valueOf(usuario2))
                .andExpect(jsonPath("$.totalElementos").value(0));

        // período de cadastro (datas no fuso America/Sao_Paulo, ambas inclusivas)
        LocalDate hoje = LocalDate.now(Criterios.FUSO);
        listar("/api/obrigacoes", "titulo", token, "criadoEmDe", hoje.toString(), "criadoEmAte", hoje.toString())
                .andExpect(jsonPath("$.totalElementos").value(2));
        listar("/api/obrigacoes", "titulo", token, "criadoEmAte", hoje.minusDays(1).toString())
                .andExpect(jsonPath("$.totalElementos").value(0));
        listar("/api/obrigacoes", "titulo", token, "criadoEmDe", hoje.plusDays(1).toString())
                .andExpect(jsonPath("$.totalElementos").value(0));

        // todos os filtros juntos
        listar("/api/obrigacoes", "titulo", "sped", "descricao", "ANUAL", "dataVencimentoDe", "2027-06-20",
                "dataVencimentoAte", "2027-06-20", "status", "EM_ANDAMENTO", "empresaId", String.valueOf(empresa2),
                "responsavelId", String.valueOf(usuario2), "criadoEmDe", hoje.toString(),
                "criadoEmAte", hoje.toString())
                .andExpect(jsonPath("$.conteudo[*].id").value(contains((int) sped)));

        // "_" digitado é literal, não curinga do LIKE
        listar("/api/obrigacoes", "titulo", token.substring(0, 4) + "_" + token.substring(5))
                .andExpect(jsonPath("$.totalElementos").value(0));
    }

    @Test
    void filtroDeObrigacoesComPeriodoInvertidoRetorna400() throws Exception {
        listar("/api/obrigacoes", "dataVencimentoDe", "2027-02-01", "dataVencimentoAte", "2027-01-31")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.dataVencimentoAte").exists());
        listar("/api/obrigacoes", "criadoEmDe", "2026-02-01", "criadoEmAte", "2026-01-31")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.criadoEmAte").exists());
    }

    @Test
    void listagemComTamanhoForaDoLimiteRetorna400() throws Exception {
        mockMvc.perform(get("/api/empresas").param("tamanho", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.tamanho").value("O tamanho da página deve estar entre 1 e 100"));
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
    void historicoRegistraACriacaoEACadaAvancoEmOrdem() throws Exception {
        long obrigacaoId = criarObrigacaoNova();
        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isOk());
        alterarStatus(obrigacaoId, "CONCLUIDA").andExpect(status().isOk());

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/historico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].statusAnterior").doesNotExist())
                .andExpect(jsonPath("$[0].statusNovo").value("PENDENTE"))
                .andExpect(jsonPath("$[1].statusAnterior").value("PENDENTE"))
                .andExpect(jsonPath("$[1].statusNovo").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$[2].statusAnterior").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$[2].statusNovo").value("CONCLUIDA"))
                .andExpect(jsonPath("$[0].alteradoEm").isNotEmpty())
                .andExpect(jsonPath("$[2].alteradoEm").isNotEmpty());
    }

    @Test
    void transicaoInvalidaNaoAcrescentaLinhaNoHistorico() throws Exception {
        long obrigacaoId = criarObrigacaoNova();

        alterarStatus(obrigacaoId, "CONCLUIDA").andExpect(status().isUnprocessableContent());

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/historico"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].statusNovo").value("PENDENTE"));
    }

    @Test
    void historicoDeObrigacaoInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/api/obrigacoes/999999999/historico"))
                .andExpect(status().isNotFound());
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

    @Test
    void vencimentoAnteriorAHojeRetorna400NoCampoNoCadastroENaEdicao() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        String mensagem = "A data de vencimento não pode ser anterior a hoje";

        // O relógio dos testes está em 2026-01-01: 2025-12-31 é ontem.
        String ontem = """
                {"titulo":"Entregar DCTF","dataVencimento":"2025-12-31","empresaId":%d,"responsavelId":%d}"""
                .formatted(empresaId, usuarioId);
        mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON).content(ontem))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.dataVencimento").value(mensagem));

        long obrigacaoId = criarObrigacao(empresaId, usuarioId);
        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId).contentType(MediaType.APPLICATION_JSON).content(ontem))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.dataVencimento").value(mensagem));
        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId))
                .andExpect(jsonPath("$.dataVencimento").value("2026-12-31"));

        String hoje = ontem.replace("2025-12-31", "2026-01-01");
        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId).contentType(MediaType.APPLICATION_JSON).content(hoje))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataVencimento").value("2026-01-01"));
    }

    @Test
    void obrigacaoVencidaPodeSerEditadaMantendoOVencimento() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        long obrigacaoId = criarObrigacao(empresaId, usuarioId);
        // A API não cadastra vencimento passado: simula uma obrigação que venceu direto no banco.
        jdbcTemplate.update("UPDATE obrigacao SET data_vencimento = '2025-12-20' WHERE id = ?", obrigacaoId);

        String mantido = """
                {"titulo":"Título corrigido","dataVencimento":"2025-12-20","empresaId":%d,"responsavelId":%d}"""
                .formatted(empresaId, usuarioId);
        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId).contentType(MediaType.APPLICATION_JSON).content(mantido))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Título corrigido"))
                .andExpect(jsonPath("$.dataVencimento").value("2025-12-20"));

        String outraDataPassada = mantido.replace("2025-12-20", "2025-12-21");
        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId).contentType(MediaType.APPLICATION_JSON)
                        .content(outraDataPassada))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.dataVencimento")
                        .value("A data de vencimento não pode ser anterior a hoje"));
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
        primeiraPagina("/api/empresas", "situacao", "INATIVO")
                .andExpect(jsonPath("$.conteudo[*].id").value(hasItem((int) empresaId)));
    }

    @Test
    void edicaoNaoPodeTrocarParaEmpresaOuUsuarioInativo() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        long obrigacaoId = criarObrigacao(empresaId, usuarioId);
        long empresaInativaId = criarEmpresa(cnpjValido());
        long usuarioInativoId = criarUsuario(emailUnico());
        mockMvc.perform(patch("/api/empresas/" + empresaInativaId + "/inativar")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/usuarios/" + usuarioInativoId + "/inativar")).andExpect(status().isOk());

        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId)
                        .contentType(MediaType.APPLICATION_JSON).content(obrigacaoJson(empresaInativaId, usuarioId)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Empresa inativa não pode ser vinculada a uma obrigação."));
        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId)
                        .contentType(MediaType.APPLICATION_JSON).content(obrigacaoJson(empresaId, usuarioInativoId)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Usuário inativo não pode ser responsável por uma obrigação."));

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId))
                .andExpect(jsonPath("$.empresa.id").value(empresaId))
                .andExpect(jsonPath("$.responsavel.id").value(usuarioId));
    }

    @Test
    void edicaoMantendoVinculoQueFicouInativoEPermitida() throws Exception {
        long empresaId = criarEmpresa(cnpjValido());
        long usuarioId = criarUsuario(emailUnico());
        long obrigacaoId = criarObrigacao(empresaId, usuarioId);
        mockMvc.perform(patch("/api/empresas/" + empresaId + "/inativar")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/usuarios/" + usuarioId + "/inativar")).andExpect(status().isOk());

        String corrigida = """
                {"titulo":"Entregar DCTF retificadora","dataVencimento":"2026-12-31",
                 "empresaId":%d,"responsavelId":%d}""".formatted(empresaId, usuarioId);
        mockMvc.perform(put("/api/obrigacoes/" + obrigacaoId)
                        .contentType(MediaType.APPLICATION_JSON).content(corrigida))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Entregar DCTF retificadora"))
                .andExpect(jsonPath("$.empresa.id").value(empresaId))
                .andExpect(jsonPath("$.responsavel.id").value(usuarioId));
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
    void emailDeEmpresaDuplicadoRetorna409NoCadastroENaEdicao() throws Exception {
        String email = emailUnico();
        criarEmpresa("Joalheria Ltda", cnpjValido(), email);

        mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razaoSocial\":\"Outra Ltda\",\"cnpj\":\"" + cnpjValido()
                                + "\",\"email\":\"" + email.toUpperCase() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Já existe uma empresa cadastrada com o e-mail " + email));

        long outra = criarEmpresa("Outra Ltda", cnpjValido(), emailUnico());
        mockMvc.perform(put("/api/empresas/" + outra).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razaoSocial\":\"Outra Ltda\",\"cnpj\":\"" + cnpjValido()
                                + "\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Já existe outra empresa cadastrada com o e-mail " + email));

        // O e-mail é opcional: várias empresas sem e-mail continuam permitidas.
        criarEmpresa(cnpjValido());
        criarEmpresa(cnpjValido());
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
    void anexoNaoPodeSerEnviadoParaObrigacaoConcluida() throws Exception {
        long obrigacaoId = criarObrigacaoNova();
        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isOk());
        alterarStatus(obrigacaoId, "CONCLUIDA").andExpect(status().isOk());
        long arquivosAntes = quantidadeDeArquivosNoDisco();

        mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                        .file(new MockMultipartFile("arquivo", "recibo.txt", "text/plain", "ok".getBytes())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail")
                        .value("Obrigação concluída não pode ter anexos enviados ou excluídos."));

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos"))
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(quantidadeDeArquivosNoDisco()).isEqualTo(arquivosAntes);
    }

    @Test
    void anexoExcluidoSaiDaListagemEDoDiscoENaoPodeMaisSerBaixado() throws Exception {
        long obrigacaoId = criarObrigacaoNova();
        long mantido = idDe(mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                .file(new MockMultipartFile("arquivo", "fica.txt", "text/plain", "fica".getBytes()))));
        long excluido = idDe(mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                .file(new MockMultipartFile("arquivo", "sai.txt", "text/plain", "sai".getBytes()))));
        long arquivosAntes = quantidadeDeArquivosNoDisco();

        mockMvc.perform(delete("/api/obrigacoes/" + obrigacaoId + "/anexos/" + excluido))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(mantido));
        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos/" + excluido + "/download"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos/" + mantido + "/download"))
                .andExpect(status().isOk())
                .andExpect(content().bytes("fica".getBytes()));
        assertThat(quantidadeDeArquivosNoDisco()).isEqualTo(arquivosAntes - 1);
    }

    @Test
    void excluirAnexoInexistenteOuDeOutraObrigacaoRetorna404() throws Exception {
        long dona = criarObrigacaoNova();
        long outra = criarObrigacaoNova();
        long anexoId = idDe(mockMvc.perform(multipart("/api/obrigacoes/" + dona + "/anexos")
                .file(new MockMultipartFile("arquivo", "x.txt", "text/plain", "x".getBytes()))));

        mockMvc.perform(delete("/api/obrigacoes/" + outra + "/anexos/" + anexoId))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/obrigacoes/" + dona + "/anexos/999999999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/obrigacoes/" + dona + "/anexos"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void anexoDeObrigacaoConcluidaNaoPodeSerExcluido() throws Exception {
        long obrigacaoId = criarObrigacaoNova();
        long anexoId = idDe(mockMvc.perform(multipart("/api/obrigacoes/" + obrigacaoId + "/anexos")
                .file(new MockMultipartFile("arquivo", "recibo.txt", "text/plain", "ok".getBytes()))));
        alterarStatus(obrigacaoId, "EM_ANDAMENTO").andExpect(status().isOk());
        alterarStatus(obrigacaoId, "CONCLUIDA").andExpect(status().isOk());
        long arquivosAntes = quantidadeDeArquivosNoDisco();

        mockMvc.perform(delete("/api/obrigacoes/" + obrigacaoId + "/anexos/" + anexoId))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail")
                        .value("Obrigação concluída não pode ter anexos enviados ou excluídos."));

        mockMvc.perform(get("/api/obrigacoes/" + obrigacaoId + "/anexos"))
                .andExpect(jsonPath("$.length()").value(1));
        assertThat(quantidadeDeArquivosNoDisco()).isEqualTo(arquivosAntes);
    }

    // ---------- apoio ----------

    private long quantidadeDeArquivosNoDisco() throws IOException {
        try (Stream<Path> arquivos = Files.list(diretorioUploads)) {
            return arquivos.count();
        }
    }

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
        return criarUsuario("Maria Souza", email);
    }

    private long criarUsuario(String nome, String email) throws Exception {
        return idDe(mockMvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"" + nome + "\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.situacao").value("ATIVO")));
    }

    /** Lista usuários com os parâmetros informados em pares (nome, valor). */
    private ResultActions listarUsuarios(String... parametros) throws Exception {
        return listar("/api/usuarios", parametros);
    }

    /** Faz GET na listagem com os parâmetros informados em pares (nome, valor). */
    private ResultActions listar(String url, String... parametros) throws Exception {
        var requisicao = get(url);
        for (int i = 0; i < parametros.length; i += 2) {
            requisicao.param(parametros[i], parametros[i + 1]);
        }
        return mockMvc.perform(requisicao);
    }

    private static String tokenUnico() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private long criarEmpresa(String razaoSocial, String cnpj, String email) throws Exception {
        return idDe(mockMvc.perform(post("/api/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razaoSocial\":\"" + razaoSocial + "\",\"cnpj\":\"" + cnpj
                                + "\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isCreated()));
    }

    private long criarObrigacao(String titulo, String descricao, String vencimento, long empresaId, long usuarioId)
            throws Exception {
        return idDe(mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"" + titulo + "\",\"descricao\":\"" + descricao
                                + "\",\"dataVencimento\":\"" + vencimento + "\",\"empresaId\":" + empresaId
                                + ",\"responsavelId\":" + usuarioId + "}"))
                .andExpect(status().isCreated()));
    }

    private long criarObrigacao(long empresaId, long usuarioId) throws Exception {
        return idDe(mockMvc.perform(post("/api/obrigacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(obrigacaoJson(empresaId, usuarioId)))
                .andExpect(status().isCreated()));
    }

    /**
     * O banco é compartilhado entre os testes e a ordem é por data de criação decrescente, então o registro
     * recém-criado está na primeira página da listagem filtrada.
     */
    private ResultActions primeiraPagina(String url, String filtro, String valor) throws Exception {
        return mockMvc.perform(get(url).param(filtro, valor).param("tamanho", "100"));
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
