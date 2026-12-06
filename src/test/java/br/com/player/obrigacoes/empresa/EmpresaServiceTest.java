package br.com.player.obrigacoes.empresa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.player.obrigacoes.empresa.dto.EmpresaFiltro;
import br.com.player.obrigacoes.empresa.dto.EmpresaRequest;
import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.exception.ConflitoException;
import br.com.player.obrigacoes.shared.exception.FiltroInvalidoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class EmpresaServiceTest {

    @Mock
    private EmpresaRepository repository;

    @InjectMocks
    private EmpresaService service;

    private Empresa empresaExistente() {
        return new Empresa("Padaria Ltda", "11222333000181", "contato@padaria.com");
    }

    @Test
    void cadastrarNormalizaCnpjEEmailEPersiste() {
        when(repository.existsByCnpj("11222333000181")).thenReturn(false);
        when(repository.save(any(Empresa.class))).thenAnswer(inv -> inv.getArgument(0));

        Empresa salva = service.cadastrar(
                new EmpresaRequest("  Padaria Ltda  ", "11.222.333/0001-81", "  CONTATO@Padaria.com "));

        assertThat(salva.getRazaoSocial()).isEqualTo("Padaria Ltda");
        assertThat(salva.getCnpj()).isEqualTo("11222333000181");
        assertThat(salva.getEmail()).isEqualTo("contato@padaria.com");
        assertThat(salva.isAtiva()).isTrue();
    }

    @Test
    void cadastrarGravaEmailNuloQuandoNaoInformado() {
        when(repository.save(any(Empresa.class))).thenAnswer(inv -> inv.getArgument(0));

        Empresa salva = service.cadastrar(new EmpresaRequest("Padaria Ltda", "11222333000181", "  "));

        assertThat(salva.getEmail()).isNull();
        verify(repository, never()).existsByEmail(any());
    }

    @Test
    void cadastrarComEmailDuplicadoLancaConflito() {
        when(repository.existsByEmail("contato@padaria.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(
                new EmpresaRequest("Padaria Ltda", "11.222.333/0001-81", " Contato@Padaria.com ")))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("contato@padaria.com");

        verify(repository, never()).save(any());
    }

    @Test
    void cadastrarComCnpjDuplicadoLancaConflito() {
        when(repository.existsByCnpj("11222333000181")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(
                new EmpresaRequest("Padaria Ltda", "11.222.333/0001-81", null)))
                .isInstanceOf(ConflitoException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void listarSemFiltroConsultaComSpecificationNaPaginaPedida() {
        Empresa inativa = empresaExistente();
        inativa.inativar();
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(empresaExistente(), inativa)));

        Page<Empresa> resultado = service.listar(EmpresaFiltro.semFiltro(), pageable);

        assertThat(resultado.getContent()).extracting(Empresa::getSituacao)
                .containsExactly(Situacao.ATIVO, Situacao.INATIVO);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listarComFiltrosRepassaAPaginaInformada() {
        Empresa inativa = empresaExistente();
        inativa.inativar();
        Pageable pageable = PageRequest.of(2, 5);
        when(repository.findAll(any(Specification.class), eq(pageable))).thenReturn(new PageImpl<>(List.of(inativa)));
        EmpresaFiltro filtro = new EmpresaFiltro("padaria", "contato", "11.222", Situacao.INATIVO,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        assertThat(service.listar(filtro, pageable).getContent()).containsExactly(inativa);
    }

    @Test
    void filtroComDataInicialDepoisDaFinalLancaFiltroInvalido() {
        assertThatThrownBy(() -> new EmpresaFiltro(null, null, null, null,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 31)))
                .isInstanceOf(FiltroInvalidoException.class)
                .extracting("campo").isEqualTo("criadoEmAte");
    }

    @Test
    void buscarPorIdInexistenteLancaNaoEncontrado() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorId(99L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessageContaining("99");
    }

    @Test
    void atualizarAlteraOsDadosDaEmpresa() {
        Empresa empresa = empresaExistente();
        when(repository.findById(1L)).thenReturn(Optional.of(empresa));
        when(repository.existsByCnpjAndIdNot("45723174000110", 1L)).thenReturn(false);

        Empresa atualizada = service.atualizar(1L,
                new EmpresaRequest("Padaria Nova SA", "45.723.174/0001-10", "novo@padaria.com"));

        assertThat(atualizada.getRazaoSocial()).isEqualTo("Padaria Nova SA");
        assertThat(atualizada.getCnpj()).isEqualTo("45723174000110");
        assertThat(atualizada.getEmail()).isEqualTo("novo@padaria.com");
    }

    @Test
    void atualizarComCnpjDeOutraEmpresaLancaConflito() {
        Empresa empresa = empresaExistente();
        when(repository.findById(1L)).thenReturn(Optional.of(empresa));
        when(repository.existsByCnpjAndIdNot("45723174000110", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(1L,
                new EmpresaRequest("Padaria Ltda", "45723174000110", null)))
                .isInstanceOf(ConflitoException.class);

        assertThat(empresa.getCnpj()).isEqualTo("11222333000181");
    }

    @Test
    void atualizarComEmailDeOutraEmpresaLancaConflito() {
        Empresa empresa = empresaExistente();
        when(repository.findById(1L)).thenReturn(Optional.of(empresa));
        when(repository.existsByEmailAndIdNot("outra@empresa.com", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.atualizar(1L,
                new EmpresaRequest("Padaria Ltda", "11222333000181", "outra@empresa.com")))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("outra@empresa.com");

        assertThat(empresa.getEmail()).isEqualTo("contato@padaria.com");
    }

    @Test
    void atualizarEmpresaInexistenteLancaNaoEncontrado() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(7L,
                new EmpresaRequest("Padaria Ltda", "11222333000181", null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void inativarMudaASituacaoSemExcluirORegistro() {
        Empresa empresa = empresaExistente();
        when(repository.findById(1L)).thenReturn(Optional.of(empresa));

        Empresa resultado = service.inativar(1L);

        assertThat(resultado.getSituacao()).isEqualTo(Situacao.INATIVO);
        verify(repository, never()).delete(any(Empresa.class));
        verify(repository, never()).deleteById(any());
    }

    @Test
    void ativarReativaEmpresaInativa() {
        Empresa empresa = empresaExistente();
        empresa.inativar();
        when(repository.findById(1L)).thenReturn(Optional.of(empresa));

        Empresa resultado = service.ativar(1L);

        assertThat(resultado.getSituacao()).isEqualTo(Situacao.ATIVO);
    }

    @Test
    void inativarEmpresaInexistenteLancaNaoEncontrado() {
        when(repository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.inativar(5L)).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
