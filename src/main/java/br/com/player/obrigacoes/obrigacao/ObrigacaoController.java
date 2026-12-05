package br.com.player.obrigacoes.obrigacao;

import br.com.player.obrigacoes.obrigacao.dto.AlterarStatusRequest;
import br.com.player.obrigacoes.obrigacao.dto.HistoricoStatusResponse;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoFiltro;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoRequest;
import br.com.player.obrigacoes.obrigacao.dto.ObrigacaoResponse;
import br.com.player.obrigacoes.shared.web.PaginaResponse;
import br.com.player.obrigacoes.shared.web.Paginacao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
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
    public PaginaResponse<ObrigacaoResponse> listar(
            @RequestParam(required = false) String titulo,
            @RequestParam(required = false) String descricao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataVencimentoDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataVencimentoAte,
            @RequestParam(required = false) StatusObrigacao status,
            @RequestParam(required = false) Long empresaId,
            @RequestParam(required = false) Long responsavelId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoEmDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoEmAte,
            @RequestParam(defaultValue = Paginacao.PAGINA_PADRAO) @Min(value = 0, message = Paginacao.MSG_PAGINA)
            int pagina,
            @RequestParam(defaultValue = Paginacao.TAMANHO_PADRAO)
            @Min(value = 1, message = Paginacao.MSG_TAMANHO)
            @Max(value = Paginacao.TAMANHO_MAXIMO, message = Paginacao.MSG_TAMANHO) int tamanho) {
        ObrigacaoFiltro filtro = new ObrigacaoFiltro(titulo, descricao, dataVencimentoDe, dataVencimentoAte,
                status, empresaId, responsavelId, criadoEmDe, criadoEmAte);
        return PaginaResponse.de(service.listar(filtro, Paginacao.de(pagina, tamanho)), ObrigacaoResponse::from);
    }

    @GetMapping("/{id}")
    public ObrigacaoResponse buscarPorId(@PathVariable Long id) {
        return ObrigacaoResponse.from(service.buscarPorId(id));
    }

    @PutMapping("/{id}")
    public ObrigacaoResponse atualizar(@PathVariable Long id, @Valid @RequestBody ObrigacaoRequest request) {
        return ObrigacaoResponse.from(service.atualizar(id, request));
    }

    @GetMapping("/{id}/historico")
    public List<HistoricoStatusResponse> historico(@PathVariable Long id) {
        return service.historico(id).stream().map(HistoricoStatusResponse::from).toList();
    }

    @PatchMapping("/{id}/status")
    public ObrigacaoResponse alterarStatus(@PathVariable Long id,
            @Valid @RequestBody AlterarStatusRequest request) {
        return ObrigacaoResponse.from(service.alterarStatus(id, request.status()));
    }
}
