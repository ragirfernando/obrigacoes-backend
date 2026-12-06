package br.com.player.obrigacoes.empresa;

import br.com.player.obrigacoes.empresa.dto.EmpresaFiltro;
import br.com.player.obrigacoes.empresa.dto.EmpresaRequest;
import br.com.player.obrigacoes.shared.exception.ConflitoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmpresaService {

    private final EmpresaRepository repository;

    public EmpresaService(EmpresaRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Empresa cadastrar(EmpresaRequest request) {
        String cnpj = normalizarCnpj(request.cnpj());
        if (repository.existsByCnpj(cnpj)) {
            throw new ConflitoException("Já existe uma empresa cadastrada com o CNPJ " + cnpj);
        }
        String email = normalizarEmail(request.email());
        if (email != null && repository.existsByEmail(email)) {
            throw new ConflitoException("Já existe uma empresa cadastrada com o e-mail " + email);
        }
        return repository.save(new Empresa(request.razaoSocial().trim(), cnpj, email));
    }

    @Transactional(readOnly = true)
    public Page<Empresa> listar(EmpresaFiltro filtro, Pageable pageable) {
        return repository.findAll(EmpresaSpecs.doFiltro(filtro), pageable);
    }

    @Transactional(readOnly = true)
    public Empresa buscarPorId(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Empresa", id));
    }

    @Transactional
    public Empresa atualizar(Long id, EmpresaRequest request) {
        Empresa empresa = buscarPorId(id);
        String cnpj = normalizarCnpj(request.cnpj());
        if (repository.existsByCnpjAndIdNot(cnpj, id)) {
            throw new ConflitoException("Já existe outra empresa cadastrada com o CNPJ " + cnpj);
        }
        String email = normalizarEmail(request.email());
        if (email != null && repository.existsByEmailAndIdNot(email, id)) {
            throw new ConflitoException("Já existe outra empresa cadastrada com o e-mail " + email);
        }
        empresa.atualizar(request.razaoSocial().trim(), cnpj, email);
        return empresa;
    }

    @Transactional
    public Empresa ativar(Long id) {
        Empresa empresa = buscarPorId(id);
        empresa.ativar();
        return empresa;
    }

    @Transactional
    public Empresa inativar(Long id) {
        Empresa empresa = buscarPorId(id);
        empresa.inativar();
        return empresa;
    }

    private String normalizarCnpj(String cnpj) {
        return cnpj.replaceAll("\\D", "");
    }

    private String normalizarEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase();
    }
}
