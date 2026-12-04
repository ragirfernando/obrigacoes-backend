package br.com.player.obrigacoes.empresa;

import br.com.player.obrigacoes.empresa.dto.EmpresaFiltro;
import br.com.player.obrigacoes.empresa.dto.EmpresaRequest;
import br.com.player.obrigacoes.empresa.dto.EmpresaResponse;
import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.web.PaginaResponse;
import br.com.player.obrigacoes.shared.web.Paginacao;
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
    public PaginaResponse<EmpresaResponse> listar(
            @RequestParam(required = false) String razaoSocial,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String cnpj,
            @RequestParam(required = false) Situacao situacao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoEmDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoEmAte,
            @RequestParam(defaultValue = Paginacao.PAGINA_PADRAO) @Min(value = 0, message = Paginacao.MSG_PAGINA)
            int pagina,
            @RequestParam(defaultValue = Paginacao.TAMANHO_PADRAO)
            @Min(value = 1, message = Paginacao.MSG_TAMANHO)
            @Max(value = Paginacao.TAMANHO_MAXIMO, message = Paginacao.MSG_TAMANHO) int tamanho) {
        EmpresaFiltro filtro = new EmpresaFiltro(razaoSocial, email, cnpj, situacao, criadoEmDe, criadoEmAte);
        return PaginaResponse.de(service.listar(filtro, Paginacao.de(pagina, tamanho)), EmpresaResponse::from);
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
