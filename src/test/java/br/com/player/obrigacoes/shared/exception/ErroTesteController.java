package br.com.player.obrigacoes.shared.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Controller usado só nos testes: dispara cada tipo de erro para validar o formato das respostas. */
@RestController
@RequestMapping("/teste-erros")
class ErroTesteController {

    enum Cor {
        AZUL,
        VERDE
    }

    record Corpo(@NotBlank(message = "O nome é obrigatório") String nome, Cor cor) {
    }

    @PostMapping("/corpo")
    String corpo(@Valid @RequestBody Corpo corpo) {
        return "ok";
    }

    @GetMapping("/{id}")
    String porId(@PathVariable Long id) {
        return "ok";
    }

    @GetMapping("/filtro")
    String filtro(@RequestParam Cor cor) {
        return "ok";
    }

    @GetMapping("/pagina")
    String pagina(@RequestParam @Min(value = 1, message = "A página deve ser maior que zero") int numero) {
        return "ok";
    }

    @GetMapping("/nao-encontrado")
    String naoEncontrado() {
        throw new RecursoNaoEncontradoException("Empresa", 7L);
    }

    @GetMapping("/conflito")
    String conflito() {
        throw new ConflitoException("CNPJ já cadastrado");
    }

    @GetMapping("/campo")
    String campo() {
        throw new CampoInvalidoException("dataVencimento", "Campo inválido");
    }

    @GetMapping("/regra")
    String regra() {
        throw new RegraNegocioException("Regra violada");
    }

    @GetMapping("/integridade")
    String integridade() {
        throw new DataIntegrityViolationException("Duplicate entry 'x' for key 'uk_empresa_cnpj'");
    }

    @GetMapping("/arquivo-invalido")
    String arquivoInvalido() {
        throw new ArquivoInvalidoException("O arquivo enviado está vazio.");
    }

    @GetMapping("/armazenamento")
    String armazenamento() {
        throw new ArmazenamentoException("/var/uploads/segredo: permissão negada");
    }

    @GetMapping("/inesperado")
    String inesperado() {
        throw new IllegalStateException("senha do banco: segredo123");
    }

    @PatchMapping("/somente-patch")
    String somentePatch() {
        return "ok";
    }
}
