package br.com.player.obrigacoes.obrigacao;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.empresa.EmpresaService;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoFiltro;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoRequest;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.usuario.Usuario;
import br.com.player.obrigacoes.usuario.UsuarioService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Orquestra os casos de uso; as regras de negócio (status, inativos) ficam na entidade Obrigacao. */
@Service
public class ObrigacaoService {

    private final ObrigacaoRepository repository;
    private final HistoricoStatusRepository historicoRepository;
    private final EmpresaService empresaService;
    private final UsuarioService usuarioService;
    private final Clock relogio;

    public ObrigacaoService(ObrigacaoRepository repository, HistoricoStatusRepository historicoRepository,
            EmpresaService empresaService, UsuarioService usuarioService, Clock relogio) {
        this.repository = repository;
        this.historicoRepository = historicoRepository;
        this.empresaService = empresaService;
        this.usuarioService = usuarioService;
        this.relogio = relogio;
    }

    @Transactional
    public Obrigacao cadastrar(ObrigacaoRequest request) {
        Empresa empresa = empresaService.buscarPorId(request.empresaId());
        Usuario responsavel = usuarioService.buscarPorId(request.responsavelId());
        Obrigacao obrigacao = repository.save(new Obrigacao(request.titulo().trim(), request.descricao(),
                request.dataVencimento(), empresa, responsavel, LocalDate.now(relogio)));
        historicoRepository.save(HistoricoStatus.criacao(obrigacao));
        return obrigacao;
    }

    @Transactional(readOnly = true)
    public Page<Obrigacao> listar(ObrigacaoFiltro filtro, Pageable pageable) {
        return repository.findAll(ObrigacaoSpecs.doFiltro(filtro), pageable);
    }

    @Transactional(readOnly = true)
    public Obrigacao buscarPorId(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Obrigação", id));
    }

    @Transactional
    public Obrigacao atualizar(Long id, ObrigacaoRequest request) {
        Obrigacao obrigacao = buscarPorId(id);
        Empresa empresa = empresaService.buscarPorId(request.empresaId());
        Usuario responsavel = usuarioService.buscarPorId(request.responsavelId());
        obrigacao.atualizar(request.titulo().trim(), request.descricao(), request.dataVencimento(),
                empresa, responsavel, LocalDate.now(relogio));
        return obrigacao;
    }

    @Transactional
    public Obrigacao alterarStatus(Long id, StatusObrigacao destino) {
        Obrigacao obrigacao = buscarPorId(id);
        StatusObrigacao anterior = obrigacao.getStatus();
        obrigacao.alterarStatus(destino);
        historicoRepository.save(HistoricoStatus.transicao(obrigacao, anterior, destino));
        return obrigacao;
    }

    /** Mudanças de status em ordem cronológica; 404 se a obrigação não existir. */
    @Transactional(readOnly = true)
    public List<HistoricoStatus> historico(Long id) {
        buscarPorId(id);
        return historicoRepository.findAllByObrigacaoIdOrderByAlteradoEmAscIdAsc(id);
    }
}
