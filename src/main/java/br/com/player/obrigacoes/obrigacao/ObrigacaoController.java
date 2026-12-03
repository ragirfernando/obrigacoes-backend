package br.com.player.obrigacoes.obrigacao;

import br.com.player.obrigacoes.obrigacao.dto.AlterarStatusRequest;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoRequest;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoResponse;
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
@RequestMapping("/api/obrigacoes")
public class ObrigacaoController {

    private final ObrigacaoService service;

    public ObrigacaoController(ObrigacaoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ObrigacaoResponse> cadastrar(@Valid @RequestBody ObrigacaoRequest request) {
        Obrigacao obrigacao = service.cadastrar(request);
        URI location = URI.create("/api/obrigacoes/" + obrigacao.getId());
        return ResponseEntity.created(location).body(ObrigacaoResponse.from(obrigacao));
    }

    @GetMapping
    public List<ObrigacaoResponse> listar(@RequestParam(required = false) StatusObrigacao status) {
        return service.listar(status).stream().map(ObrigacaoResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ObrigacaoResponse buscarPorId(@PathVariable Long id) {
        return ObrigacaoResponse.from(service.buscarPorId(id));
    }

    @PutMapping("/{id}")
    public ObrigacaoResponse atualizar(@PathVariable Long id, @Valid @RequestBody ObrigacaoRequest request) {
        return ObrigacaoResponse.from(service.atualizar(id, request));
    }

    @PatchMapping("/{id}/status")
    public ObrigacaoResponse alterarStatus(@PathVariable Long id,
            @Valid @RequestBody AlterarStatusRequest request) {
        return ObrigacaoResponse.from(service.alterarStatus(id, request.status()));
    }
}
