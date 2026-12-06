package br.com.player.obrigacoes.obrigacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.empresa.EmpresaService;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoFiltro;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoRequest;
import br.com.player.obrigacoes.shared.exception.CampoInvalidoException;
import br.com.player.obrigacoes.shared.exception.FiltroInvalidoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.shared.exception.RegraNegocioException;
import br.com.player.obrigacoes.usuario.Usuario;
import br.com.player.obrigacoes.usuario.UsuarioService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ObrigacaoServiceTest {

    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 12, 31);
    private static final LocalDate HOJE = LocalDate.of(2026, 1, 1);
    private static final Clock RELOGIO = Clock.fixed(
            HOJE.atTime(12, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(), ZoneId.of("America/Sao_Paulo"));

    @Mock
    private ObrigacaoRepository repository;

    @Mock
    private HistoricoStatusRepository historicoRepository;

    @Mock
    private EmpresaService empresaService;

    @Mock
    private UsuarioService usuarioService;

    private ObrigacaoService service;

    private Empresa empresa;
    private Usuario responsavel;

    @BeforeEach
    void preparar() {
        service = new ObrigacaoService(repository, historicoRepository, empresaService, usuarioService, RELOGIO);
        empresa = new Empresa("Padaria Ltda", "11222333000181", null);
        ReflectionTestUtils.setField(empresa, "id", 1L);
        responsavel = new Usuario("Maria Souza", "maria@escritorio.com");
        ReflectionTestUtils.setField(responsavel, "id", 2L);
    }

    private ObrigacaoRequest request() {
        return new ObrigacaoRequest("  Entregar DCTF  ", "Declaração mensal", VENCIMENTO, 1L, 2L);
    }

    private Obrigacao obrigacaoExistente() {
        return new Obrigacao("Entregar DCTF", "Declaração mensal", VENCIMENTO, empresa, responsavel, HOJE);
    }

    @Test
    void cadastrarCriaObrigacaoPendenteVinculadaAEmpresaEResponsavel() {
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);
        when(repository.save(any(Obrigacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Obrigacao salva = service.cadastrar(request());

        assertThat(salva.getTitulo()).isEqualTo("Entregar DCTF");
        assertThat(salva.getStatus()).isEqualTo(StatusObrigacao.PENDENTE);
        assertThat(salva.getEmpresa()).isSameAs(empresa);
        assertThat(salva.getResponsavel()).isSameAs(responsavel);
    }

    @Test
    void cadastrarRegistraNoHistoricoACriacaoComoPendente() {
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);
        when(repository.save(any(Obrigacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Obrigacao salva = service.cadastrar(request());

        ArgumentCaptor<HistoricoStatus> captor = ArgumentCaptor.forClass(HistoricoStatus.class);
        verify(historicoRepository).save(captor.capture());
        assertThat(captor.getValue().getObrigacao()).isSameAs(salva);
        assertThat(captor.getValue().getStatusAnterior()).isNull();
        assertThat(captor.getValue().getStatusNovo()).isEqualTo(StatusObrigacao.PENDENTE);
    }

    @Test
    void cadastrarComEmpresaInexistenteLancaNaoEncontrado() {
        when(empresaService.buscarPorId(1L)).thenThrow(new RecursoNaoEncontradoException("Empresa", 1L));

        assertThatThrownBy(() -> service.cadastrar(request()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void cadastrarComResponsavelInexistenteLancaNaoEncontrado() {
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenThrow(new RecursoNaoEncontradoException("Usuário", 2L));

        assertThatThrownBy(() -> service.cadastrar(request()))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void cadastrarComEmpresaInativaLancaRegraDeNegocioESemPersistir() {
        empresa.inativar();
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);

        assertThatThrownBy(() -> service.cadastrar(request()))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Empresa inativa");

        verify(repository, never()).save(any());
    }

    @Test
    void cadastrarComResponsavelInativoLancaRegraDeNegocioESemPersistir() {
        responsavel.inativar();
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);

        assertThatThrownBy(() -> service.cadastrar(request()))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Usuário inativo");

        verify(repository, never()).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void listarSemFiltroConsultaComSpecificationNaPaginaPedida() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(obrigacaoExistente())));

        assertThat(service.listar(ObrigacaoFiltro.semFiltro(), pageable).getContent()).hasSize(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listarComFiltrosRepassaAPaginaInformada() {
        Obrigacao obrigacao = obrigacaoExistente();
        Pageable pageable = PageRequest.of(3, 7);
        when(repository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(obrigacao)));
        ObrigacaoFiltro filtro = new ObrigacaoFiltro("dctf", "mensal", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31), StatusObrigacao.PENDENTE, 1L, 2L,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        assertThat(service.listar(filtro, pageable).getContent()).containsExactly(obrigacao);
    }

    @Test
    void filtroComPeriodoDeVencimentoInvertidoLancaFiltroInvalido() {
        assertThatThrownBy(() -> new ObrigacaoFiltro(null, null, LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 1, 31), null, null, null, null, null))
                .isInstanceOf(FiltroInvalidoException.class)
                .extracting("campo").isEqualTo("dataVencimentoAte");
    }

    @Test
    void filtroComPeriodoDeCadastroInvertidoLancaFiltroInvalido() {
        assertThatThrownBy(() -> new ObrigacaoFiltro(null, null, null, null, null, null, null,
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
    void atualizarAlteraOsDados() {
        Obrigacao obrigacao = obrigacaoExistente();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);

        Obrigacao atualizada = service.atualizar(5L,
                new ObrigacaoRequest("  Novo título ", null, VENCIMENTO.plusDays(5), 1L, 2L));

        assertThat(atualizada.getTitulo()).isEqualTo("Novo título");
        assertThat(atualizada.getDataVencimento()).isEqualTo(VENCIMENTO.plusDays(5));
    }

    @Test
    void cadastrarComVencimentoAnteriorAoDiaDoRelogioLancaErroNoCampo() {
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);

        assertThatThrownBy(() -> service.cadastrar(
                new ObrigacaoRequest("Entregar DCTF", null, HOJE.minusDays(1), 1L, 2L)))
                .isInstanceOfSatisfying(CampoInvalidoException.class,
                        ex -> assertThat(ex.getCampo()).isEqualTo("dataVencimento"));
        verify(repository, never()).save(any());
    }

    @Test
    void atualizarComVencimentoAnteriorAoDiaDoRelogioLancaErroNoCampo() {
        Obrigacao obrigacao = obrigacaoExistente();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);

        assertThatThrownBy(() -> service.atualizar(5L,
                new ObrigacaoRequest("Entregar DCTF", null, HOJE.minusDays(1), 1L, 2L)))
                .isInstanceOf(CampoInvalidoException.class);
        assertThat(obrigacao.getDataVencimento()).isEqualTo(VENCIMENTO);
    }

    @Test
    void atualizarParaResponsavelInativoLancaRegraDeNegocio() {
        Obrigacao obrigacao = obrigacaoExistente();
        Usuario inativo = new Usuario("João Lima", "joao@escritorio.com");
        ReflectionTestUtils.setField(inativo, "id", 3L);
        inativo.inativar();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));
        when(empresaService.buscarPorId(1L)).thenReturn(empresa);
        when(usuarioService.buscarPorId(3L)).thenReturn(inativo);

        assertThatThrownBy(() -> service.atualizar(5L,
                new ObrigacaoRequest("Entregar DCTF", null, VENCIMENTO, 1L, 3L)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Usuário inativo");
        assertThat(obrigacao.getResponsavel()).isSameAs(responsavel);
    }

    @Test
    void atualizarParaEmpresaInativaLancaRegraDeNegocio() {
        Obrigacao obrigacao = obrigacaoExistente();
        Empresa inativa = new Empresa("Outra Ltda", "45723174000110", null);
        ReflectionTestUtils.setField(inativa, "id", 3L);
        inativa.inativar();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));
        when(empresaService.buscarPorId(3L)).thenReturn(inativa);
        when(usuarioService.buscarPorId(2L)).thenReturn(responsavel);

        assertThatThrownBy(() -> service.atualizar(5L,
                new ObrigacaoRequest("Entregar DCTF", null, VENCIMENTO, 3L, 2L)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("Empresa inativa");
        assertThat(obrigacao.getEmpresa()).isSameAs(empresa);
    }

    @Test
    void atualizarObrigacaoInexistenteLancaNaoEncontrado() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(7L, request()))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void alterarStatusAvancaOFluxo() {
        Obrigacao obrigacao = obrigacaoExistente();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));

        Obrigacao resultado = service.alterarStatus(5L, StatusObrigacao.EM_ANDAMENTO);

        assertThat(resultado.getStatus()).isEqualTo(StatusObrigacao.EM_ANDAMENTO);
    }

    @Test
    void alterarStatusRegistraATransicaoNoHistorico() {
        Obrigacao obrigacao = obrigacaoExistente();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));

        service.alterarStatus(5L, StatusObrigacao.EM_ANDAMENTO);

        ArgumentCaptor<HistoricoStatus> captor = ArgumentCaptor.forClass(HistoricoStatus.class);
        verify(historicoRepository).save(captor.capture());
        assertThat(captor.getValue().getObrigacao()).isSameAs(obrigacao);
        assertThat(captor.getValue().getStatusAnterior()).isEqualTo(StatusObrigacao.PENDENTE);
        assertThat(captor.getValue().getStatusNovo()).isEqualTo(StatusObrigacao.EM_ANDAMENTO);
    }

    @Test
    void alterarStatusRegistraUmaLinhaPorAvanco() {
        Obrigacao obrigacao = obrigacaoExistente();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));

        service.alterarStatus(5L, StatusObrigacao.EM_ANDAMENTO);
        service.alterarStatus(5L, StatusObrigacao.CONCLUIDA);

        verify(historicoRepository, times(2)).save(any(HistoricoStatus.class));
    }

    @Test
    void alterarStatusComTransicaoInvalidaNaoRegistraNoHistorico() {
        Obrigacao obrigacao = obrigacaoExistente();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));

        assertThatThrownBy(() -> service.alterarStatus(5L, StatusObrigacao.CONCLUIDA))
                .isInstanceOf(TransicaoStatusInvalidaException.class);

        verify(historicoRepository, never()).save(any());
    }

    @Test
    void historicoDevolveOsRegistrosDaObrigacao() {
        Obrigacao obrigacao = obrigacaoExistente();
        List<HistoricoStatus> registros = List.of(HistoricoStatus.criacao(obrigacao));
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));
        when(historicoRepository.findAllByObrigacaoIdOrderByAlteradoEmAscIdAsc(5L)).thenReturn(registros);

        assertThat(service.historico(5L)).isSameAs(registros);
    }

    @Test
    void historicoDeObrigacaoInexistenteLancaNaoEncontrado() {
        when(repository.findById(8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.historico(8L))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(historicoRepository, never()).findAllByObrigacaoIdOrderByAlteradoEmAscIdAsc(any());
    }

    @Test
    void alterarStatusComTransicaoInvalidaLancaErroDeNegocio() {
        Obrigacao obrigacao = obrigacaoExistente();
        when(repository.findById(5L)).thenReturn(Optional.of(obrigacao));

        assertThatThrownBy(() -> service.alterarStatus(5L, StatusObrigacao.CONCLUIDA))
                .isInstanceOf(TransicaoStatusInvalidaException.class);
        assertThat(obrigacao.getStatus()).isEqualTo(StatusObrigacao.PENDENTE);
    }

    @Test
    void alterarStatusDeObrigacaoInexistenteLancaNaoEncontrado() {
        when(repository.findById(8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.alterarStatus(8L, StatusObrigacao.EM_ANDAMENTO))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
