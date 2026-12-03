package br.com.player.obrigacoes.empresa;

import br.com.player.obrigacoes.empresa.dto.EmpresaRequest;
import br.com.player.obrigacoes.empresa.dto.EmpresaResponse;
import br.com.player.obrigacoes.shared.domain.Situacao;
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
@RequestMapping("/api/empresas")
public class EmpresaController {

    private final EmpresaService service;

    public EmpresaController(EmpresaService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<EmpresaResponse> cadastrar(@Valid @RequestBody EmpresaRequest request) {
        Empresa empresa = service.cadastrar(request);
        URI location = URI.create("/api/empresas/" + empresa.getId());
        return ResponseEntity.created(location).body(EmpresaResponse.from(empresa));
    }

    @GetMapping
    public List<EmpresaResponse> listar(@RequestParam(required = false) Situacao situacao) {
        return service.listar(situacao).stream().map(EmpresaResponse::from).toList();
    }

    @GetMapping("/{id}")
    public EmpresaResponse buscarPorId(@PathVariable Long id) {
        return EmpresaResponse.from(service.buscarPorId(id));
    }

    @PutMapping("/{id}")
    public EmpresaResponse atualizar(@PathVariable Long id, @Valid @RequestBody EmpresaRequest request) {
        return EmpresaResponse.from(service.atualizar(id, request));
    }

    @PatchMapping("/{id}/ativar")
    public EmpresaResponse ativar(@PathVariable Long id) {
        return EmpresaResponse.from(service.ativar(id));
    }

    @PatchMapping("/{id}/inativar")
    public EmpresaResponse inativar(@PathVariable Long id) {
        return EmpresaResponse.from(service.inativar(id));
    }
}
