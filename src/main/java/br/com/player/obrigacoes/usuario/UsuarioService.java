package br.com.player.obrigacoes.usuario;

import br.com.player.obrigacoes.shared.exception.ConflitoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.usuario.dto.UsuarioFiltro;
import br.com.player.obrigacoes.usuario.dto.UsuarioRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {

    private final UsuarioRepository repository;

    public UsuarioService(UsuarioRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Usuario cadastrar(UsuarioRequest request) {
        String email = normalizarEmail(request.email());
        if (repository.existsByEmail(email)) {
            throw new ConflitoException("Já existe um usuário cadastrado com o e-mail " + email);
        }
        return repository.save(new Usuario(request.nome().trim(), email));
    }

    @Transactional(readOnly = true)
    public Page<Usuario> listar(UsuarioFiltro filtro, Pageable pageable) {
        return repository.findAll(UsuarioSpecs.doFiltro(filtro), pageable);
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorId(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Usuário", id));
    }

    @Transactional
    public Usuario atualizar(Long id, UsuarioRequest request) {
        Usuario usuario = buscarPorId(id);
        String email = normalizarEmail(request.email());
        if (repository.existsByEmailAndIdNot(email, id)) {
            throw new ConflitoException("Já existe outro usuário cadastrado com o e-mail " + email);
        }
        usuario.atualizar(request.nome().trim(), email);
        return usuario;
    }

    @Transactional
    public Usuario ativar(Long id) {
        Usuario usuario = buscarPorId(id);
        usuario.ativar();
        return usuario;
    }

    @Transactional
    public Usuario inativar(Long id) {
        Usuario usuario = buscarPorId(id);
        usuario.inativar();
        return usuario;
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase();
    }
}
