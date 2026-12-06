package br.com.player.obrigacoes.obrigacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.shared.exception.CampoInvalidoException;
import br.com.player.obrigacoes.shared.exception.RegraNegocioException;
import br.com.player.obrigacoes.usuario.Usuario;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ObrigacaoTest {

    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 12, 31);
    private static final LocalDate HOJE = LocalDate.of(2026, 1, 1);

    private Empresa empresa;
    private Usuario responsavel;

    @BeforeEach
    void preparar() {
        empresa = new Empresa("Padaria Ltda", "11222333000181", null);
        ReflectionTestUtils.setField(empresa, "id", 1L);
        responsavel = new Usuario("Maria Souza", "maria@escritorio.com");
        ReflectionTestUtils.setField(responsavel, "id", 1L);
    }

    private Obrigacao novaObrigacao() {
        return new Obrigacao("Entregar DCTF", "Declaração mensal", VENCIMENTO, empresa, responsavel, HOJE);
    }

    private Obrigacao obrigacaoConcluida() {
        Obrigacao obrigacao = novaObrigacao();
        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);
        obrigacao.alterarStatus(StatusObrigacao.CONCLUIDA);
        return obrigacao;
    }

    // ---- anexos ----

    @Test
    void anexosPodemSerAlteradosEnquantoAObrigacaoNaoEstaConcluida() {
        Obrigacao obrigacao = novaObrigacao();
        assertThatCode(obrigacao::exigirAnexosEditaveis).doesNotThrowAnyException();

        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);
        assertThatCode(obrigacao::exigirAnexosEditaveis).doesNotThrowAnyException();
    }

    @Test
    void anexosDeObrigacaoConcluidaNaoPodemSerAlterados() {
        assertThatThrownBy(obrigacaoConcluida()::exigirAnexosEditaveis)
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("Obrigação concluída não pode ter anexos enviados ou excluídos.");
    }

    // ---- criação ----

    @Test
    void obrigacaoNasceComoPendente() {
        assertThat(novaObrigacao().getStatus()).isEqualTo(StatusObrigacao.PENDENTE);
    }

    @Test
    void naoPermiteCriarComEmpresaInativa() {
        empresa.inativar();

        assertThatThrownBy(this::novaObrigacao)
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Empresa inativa");
    }

    @Test
    void naoPermiteCriarComResponsavelInativo() {
        responsavel.inativar();

        assertThatThrownBy(this::novaObrigacao)
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Usuário inativo");
    }

    // ---- fluxo de status ----

    @Test
    void percorreOFluxoCompleto() {
        Obrigacao obrigacao = novaObrigacao();

        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);
        assertThat(obrigacao.getStatus()).isEqualTo(StatusObrigacao.EM_ANDAMENTO);

        obrigacao.alterarStatus(StatusObrigacao.CONCLUIDA);
        assertThat(obrigacao.getStatus()).isEqualTo(StatusObrigacao.CONCLUIDA);
    }

    @Test
    void naoPermitePularDePendenteParaConcluida() {
        Obrigacao obrigacao = novaObrigacao();

        assertThatThrownBy(() -> obrigacao.alterarStatus(StatusObrigacao.CONCLUIDA))
                .isInstanceOf(TransicaoStatusInvalidaException.class)
                .hasMessageContaining("de Pendente para Concluída");
        assertThat(obrigacao.getStatus()).isEqualTo(StatusObrigacao.PENDENTE);
    }

    @Test
    void naoPermiteRepetirOStatusAtual() {
        Obrigacao obrigacao = novaObrigacao();

        assertThatThrownBy(() -> obrigacao.alterarStatus(StatusObrigacao.PENDENTE))
                .isInstanceOf(TransicaoStatusInvalidaException.class);
    }

    @Test
    void naoPermiteVoltarDeEmAndamentoParaPendente() {
        Obrigacao obrigacao = novaObrigacao();
        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);

        assertThatThrownBy(() -> obrigacao.alterarStatus(StatusObrigacao.PENDENTE))
                .isInstanceOf(TransicaoStatusInvalidaException.class)
                .hasMessageContaining("de Em andamento para Pendente");
        assertThat(obrigacao.getStatus()).isEqualTo(StatusObrigacao.EM_ANDAMENTO);
    }

    @Test
    void naoPermiteAlterarObrigacaoConcluida() {
        Obrigacao obrigacao = obrigacaoConcluida();

        for (StatusObrigacao destino : StatusObrigacao.values()) {
            assertThatThrownBy(() -> obrigacao.alterarStatus(destino))
                    .isInstanceOf(TransicaoStatusInvalidaException.class)
                    .hasMessageContaining("concluída não pode ter o status alterado");
        }
        assertThat(obrigacao.getStatus()).isEqualTo(StatusObrigacao.CONCLUIDA);
    }

    @Test
    void statusNuloEhTransicaoInvalida() {
        Obrigacao obrigacao = novaObrigacao();

        assertThatThrownBy(() -> obrigacao.alterarStatus(null))
                .isInstanceOf(TransicaoStatusInvalidaException.class);
    }

    @Test
    void transicaoInvalidaEUmaRegraDeNegocio() {
        assertThatThrownBy(() -> novaObrigacao().alterarStatus(StatusObrigacao.CONCLUIDA))
                .isInstanceOf(RegraNegocioException.class);
    }

    // ---- edição ----

    @Test
    void atualizarAlteraOsDadosENaoOStatus() {
        Obrigacao obrigacao = novaObrigacao();
        obrigacao.alterarStatus(StatusObrigacao.EM_ANDAMENTO);

        obrigacao.atualizar("Novo título", null, VENCIMENTO.plusDays(10), empresa, responsavel, HOJE);

        assertThat(obrigacao.getTitulo()).isEqualTo("Novo título");
        assertThat(obrigacao.getDescricao()).isNull();
        assertThat(obrigacao.getDataVencimento()).isEqualTo(VENCIMENTO.plusDays(10));
        assertThat(obrigacao.getStatus()).isEqualTo(StatusObrigacao.EM_ANDAMENTO);
    }

    @Test
    void atualizarPermiteTrocarParaResponsavelAtivo() {
        Obrigacao obrigacao = novaObrigacao();
        Usuario outro = new Usuario("João Lima", "joao@escritorio.com");
        ReflectionTestUtils.setField(outro, "id", 2L);

        obrigacao.atualizar("Entregar DCTF", null, VENCIMENTO, empresa, outro, HOJE);

        assertThat(obrigacao.getResponsavel()).isSameAs(outro);
    }

    @Test
    void atualizarNaoPermiteTrocarParaResponsavelInativo() {
        Obrigacao obrigacao = novaObrigacao();
        Usuario inativo = new Usuario("João Lima", "joao@escritorio.com");
        ReflectionTestUtils.setField(inativo, "id", 2L);
        inativo.inativar();

        assertThatThrownBy(() -> obrigacao.atualizar("Entregar DCTF", null, VENCIMENTO, empresa, inativo, HOJE))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Usuário inativo");
        assertThat(obrigacao.getResponsavel()).isSameAs(responsavel);
    }

    @Test
    void atualizarNaoPermiteTrocarParaEmpresaInativa() {
        Obrigacao obrigacao = novaObrigacao();
        Empresa inativa = new Empresa("Outra Ltda", "45723174000110", null);
        ReflectionTestUtils.setField(inativa, "id", 2L);
        inativa.inativar();

        assertThatThrownBy(() -> obrigacao.atualizar("Entregar DCTF", null, VENCIMENTO, inativa, responsavel, HOJE))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Empresa inativa");
        assertThat(obrigacao.getEmpresa()).isSameAs(empresa);
    }

    @Test
    void atualizarMantendoVinculoQueFicouInativoEPermitido() {
        Obrigacao obrigacao = novaObrigacao();
        responsavel.inativar();
        empresa.inativar();

        assertThatCode(() -> obrigacao.atualizar("Título corrigido", null, VENCIMENTO, empresa, responsavel, HOJE))
                .doesNotThrowAnyException();
        assertThat(obrigacao.getTitulo()).isEqualTo("Título corrigido");
    }

    @Test
    void naoPermiteCriarComVencimentoAnteriorAHoje() {
        assertThatThrownBy(() -> new Obrigacao("Entregar DCTF", null, HOJE.minusDays(1), empresa, responsavel, HOJE))
                .isInstanceOfSatisfying(CampoInvalidoException.class,
                        ex -> assertThat(ex.getCampo()).isEqualTo("dataVencimento"))
                .hasMessage("A data de vencimento não pode ser anterior a hoje");
    }

    @Test
    void permiteCriarComVencimentoHoje() {
        assertThatCode(() -> new Obrigacao("Entregar DCTF", null, HOJE, empresa, responsavel, HOJE))
                .doesNotThrowAnyException();
    }

    @Test
    void atualizarNaoPermiteVencimentoAnteriorAHoje() {
        Obrigacao obrigacao = novaObrigacao();

        assertThatThrownBy(() -> obrigacao.atualizar("Entregar DCTF", null, HOJE.minusDays(1), empresa, responsavel,
                HOJE))
                .isInstanceOfSatisfying(CampoInvalidoException.class,
                        ex -> assertThat(ex.getCampo()).isEqualTo("dataVencimento"));
        assertThat(obrigacao.getDataVencimento()).isEqualTo(VENCIMENTO);
    }

    @Test
    void atualizarObrigacaoVencidaMantendoOVencimentoEditaOsOutrosDados() {
        Obrigacao obrigacao = novaObrigacao();
        LocalDate depoisDoVencimento = VENCIMENTO.plusDays(1);

        obrigacao.atualizar("Título corrigido", "Nova descrição", VENCIMENTO, empresa, responsavel,
                depoisDoVencimento);

        assertThat(obrigacao.getTitulo()).isEqualTo("Título corrigido");
        assertThat(obrigacao.getDescricao()).isEqualTo("Nova descrição");
        assertThat(obrigacao.getDataVencimento()).isEqualTo(VENCIMENTO);
    }

    @Test
    void atualizarObrigacaoVencidaParaOutraDataPassadaLancaErroNoCampo() {
        Obrigacao obrigacao = novaObrigacao();
        LocalDate depoisDoVencimento = VENCIMENTO.plusDays(10);

        assertThatThrownBy(() -> obrigacao.atualizar("Título corrigido", null, VENCIMENTO.plusDays(1), empresa,
                responsavel, depoisDoVencimento))
                .isInstanceOfSatisfying(CampoInvalidoException.class,
                        ex -> assertThat(ex.getCampo()).isEqualTo("dataVencimento"));
        assertThat(obrigacao.getTitulo()).isEqualTo("Entregar DCTF");
        assertThat(obrigacao.getDataVencimento()).isEqualTo(VENCIMENTO);
    }

    @Test
    void atualizarPermiteVencimentoHoje() {
        Obrigacao obrigacao = novaObrigacao();

        obrigacao.atualizar("Entregar DCTF", null, HOJE, empresa, responsavel, HOJE);

        assertThat(obrigacao.getDataVencimento()).isEqualTo(HOJE);
    }

    @Test
    void naoPermiteEditarObrigacaoConcluida() {
        Obrigacao obrigacao = obrigacaoConcluida();

        assertThatThrownBy(() -> obrigacao.atualizar("Outro", null, VENCIMENTO, empresa, responsavel, HOJE))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("concluída não pode ser editada");
        assertThat(obrigacao.getTitulo()).isEqualTo("Entregar DCTF");
    }
}
