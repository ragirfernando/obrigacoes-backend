package br.com.player.obrigacoes.usuario;

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.usuario.dto.UsuarioRequest;
import br.com.player.obrigacoes.usuario.dto.UsuarioResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<UsuarioResponse> cadastrar(@Valid @RequestBody UsuarioRequest request) {
        Usuario usuario = service.cadastrar(request);
        URI location = URI.create("/api/usuarios/" + usuario.getId());
        return ResponseEntity.created(location).body(UsuarioResponse.from(usuario));
    }

    @GetMapping
    public List<UsuarioResponse> listar(@RequestParam(required = false) Situacao situacao) {
        return service.listar(situacao).stream().map(UsuarioResponse::from).toList();
    }

    @GetMapping("/{id}")
    public UsuarioResponse buscarPorId(@PathVariable Long id) {
        return UsuarioResponse.from(service.buscarPorId(id));
    }

    @PutMapping("/{id}")
    public UsuarioResponse atualizar(@PathVariable Long id, @Valid @RequestBody UsuarioRequest request) {
        return UsuarioResponse.from(service.atualizar(id, request));
    }

    @PatchMapping("/{id}/ativar")
    public UsuarioResponse ativar(@PathVariable Long id) {
        return UsuarioResponse.from(service.ativar(id));
    }

    @PatchMapping("/{id}/inativar")
    public UsuarioResponse inativar(@PathVariable Long id) {
        return UsuarioResponse.from(service.inativar(id));
    }
}
