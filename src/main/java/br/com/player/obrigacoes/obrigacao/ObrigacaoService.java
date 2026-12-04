package br.com.player.obrigacoes.obrigacao;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.empresa.EmpresaService;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoFiltro;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoRequest;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.usuario.Usuario;
import br.com.player.obrigacoes.usuario.UsuarioService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Orquestra os casos de uso; as regras de negócio (status, inativos) ficam na entidade Obrigacao. */
@Service
public class ObrigacaoService {

    private final ObrigacaoRepository repository;
    private final EmpresaService empresaService;
    private final UsuarioService usuarioService;

    public ObrigacaoService(ObrigacaoRepository repository, EmpresaService empresaService,
            UsuarioService usuarioService) {
        this.repository = repository;
        this.empresaService = empresaService;
        this.usuarioService = usuarioService;
    }

    @Transactional
    public Obrigacao cadastrar(ObrigacaoRequest request) {
        Empresa empresa = empresaService.buscarPorId(request.empresaId());
        Usuario responsavel = usuarioService.buscarPorId(request.responsavelId());
        return repository.save(new Obrigacao(request.titulo().trim(), request.descricao(),
                request.dataVencimento(), empresa, responsavel));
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
                empresa, responsavel);
        return obrigacao;
    }

    @Transactional
    public Obrigacao alterarStatus(Long id, StatusObrigacao destino) {
        Obrigacao obrigacao = buscarPorId(id);
        obrigacao.alterarStatus(destino);
        return obrigacao;
    }
}
