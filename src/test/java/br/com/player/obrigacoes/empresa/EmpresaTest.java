package br.com.player.obrigacoes.empresa;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.player.obrigacoes.shared.domain.Situacao;
import org.junit.jupiter.api.Test;

class EmpresaTest {

    private Empresa novaEmpresa() {
        return new Empresa("Padaria Ltda", "11222333000181", "contato@padaria.com");
    }

    @Test
    void novaEmpresaNasceAtiva() {
        Empresa empresa = novaEmpresa();

        assertThat(empresa.getSituacao()).isEqualTo(Situacao.ATIVO);
        assertThat(empresa.isAtiva()).isTrue();
    }

    @Test
    void inativarMudaSituacaoSemApagarDados() {
        Empresa empresa = novaEmpresa();

        empresa.inativar();

        assertThat(empresa.getSituacao()).isEqualTo(Situacao.INATIVO);
        assertThat(empresa.isAtiva()).isFalse();
        assertThat(empresa.getRazaoSocial()).isEqualTo("Padaria Ltda");
    }

    @Test
    void ativarReativaEmpresaInativa() {
        Empresa empresa = novaEmpresa();
        empresa.inativar();

        empresa.ativar();

        assertThat(empresa.isAtiva()).isTrue();
    }

    @Test
    void ativarEInativarSaoIdempotentes() {
        Empresa empresa = novaEmpresa();

        empresa.ativar();
        assertThat(empresa.isAtiva()).isTrue();

        empresa.inativar();
        empresa.inativar();
        assertThat(empresa.isAtiva()).isFalse();
    }

    @Test
    void atualizarAlteraOsDadosCadastrais() {
        Empresa empresa = novaEmpresa();

        empresa.atualizar("Padaria Nova SA", "45723174000110", null);

        assertThat(empresa.getRazaoSocial()).isEqualTo("Padaria Nova SA");
        assertThat(empresa.getCnpj()).isEqualTo("45723174000110");
        assertThat(empresa.getEmail()).isNull();
    }

    @Test
    void atualizarNaoAlteraASituacao() {
        Empresa empresa = novaEmpresa();
        empresa.inativar();

        empresa.atualizar("Outro Nome", "11222333000181", null);

        assertThat(empresa.isAtiva()).isFalse();
    }
}
