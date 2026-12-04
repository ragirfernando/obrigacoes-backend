package br.com.player.obrigacoes.usuario;

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.web.PaginaResponse;
import br.com.player.obrigacoes.shared.web.Paginacao;
import br.com.player.obrigacoes.usuario.dto.UsuarioFiltro;
import br.com.player.obrigacoes.usuario.dto.UsuarioRequest;
import br.com.player.obrigacoes.usuario.dto.UsuarioResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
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
    public PaginaResponse<UsuarioResponse> listar(
            @RequestParam(required = false) Situacao situacao,
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoEmDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoEmAte,
            @RequestParam(defaultValue = Paginacao.PAGINA_PADRAO) @Min(value = 0, message = Paginacao.MSG_PAGINA)
            int pagina,
            @RequestParam(defaultValue = Paginacao.TAMANHO_PADRAO)
            @Min(value = 1, message = Paginacao.MSG_TAMANHO)
            @Max(value = Paginacao.TAMANHO_MAXIMO, message = Paginacao.MSG_TAMANHO) int tamanho) {
        UsuarioFiltro filtro = new UsuarioFiltro(situacao, nome, email, criadoEmDe, criadoEmAte);
        return PaginaResponse.de(service.listar(filtro, Paginacao.de(pagina, tamanho)), UsuarioResponse::from);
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
