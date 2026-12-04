package br.com.player.obrigacoes.anexo;

import br.com.player.obrigacoes.anexo.dto.AnexoResponse;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/obrigacoes/{obrigacaoId}/anexos")
public class AnexoController {

    private final AnexoService service;

    public AnexoController(AnexoService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AnexoResponse> enviar(@PathVariable Long obrigacaoId,
            @RequestParam("arquivo") MultipartFile arquivo) {
        Anexo anexo = service.enviar(obrigacaoId, arquivo);
        URI location = URI.create("/api/obrigacoes/" + obrigacaoId + "/anexos/" + anexo.getId());
        return ResponseEntity.created(location).body(AnexoResponse.from(anexo, obrigacaoId));
    }

    @GetMapping
    public List<AnexoResponse> listar(@PathVariable Long obrigacaoId) {
        return service.listar(obrigacaoId).stream()
                .map(anexo -> AnexoResponse.from(anexo, obrigacaoId))
                .toList();
    }

    @GetMapping("/{anexoId}/download")
    public ResponseEntity<Resource> baixar(@PathVariable Long obrigacaoId, @PathVariable Long anexoId) {
        ArquivoAnexo arquivo = service.baixar(obrigacaoId, anexoId);
        Anexo anexo = arquivo.anexo();
        ContentDisposition disposicao = ContentDisposition.attachment()
                .filename(anexo.getNomeOriginal(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaTypeDe(anexo.getContentType()))
                .contentLength(anexo.getTamanhoBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
                .body(arquivo.conteudo());
    }

    @DeleteMapping("/{anexoId}")
    public ResponseEntity<Void> excluir(@PathVariable Long obrigacaoId, @PathVariable Long anexoId) {
        service.excluir(obrigacaoId, anexoId);
        return ResponseEntity.noContent().build();
    }

    private MediaType mediaTypeDe(String contentType) {
        try {
            return MediaType.parseMediaType(contentType);
        } catch (InvalidMediaTypeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
