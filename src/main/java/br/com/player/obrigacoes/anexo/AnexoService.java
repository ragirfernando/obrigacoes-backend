package br.com.player.obrigacoes.anexo;

import br.com.player.obrigacoes.obrigacao.Obrigacao;
import br.com.player.obrigacoes.obrigacao.ObrigacaoService;
import br.com.player.obrigacoes.shared.exception.ArmazenamentoException;
import br.com.player.obrigacoes.shared.exception.ArquivoInvalidoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import br.com.player.obrigacoes.shared.storage.ArmazenamentoArquivos;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AnexoService {

    private static final Logger LOG = LoggerFactory.getLogger(AnexoService.class);

    private static final int TAMANHO_MAXIMO_NOME = 255;
    private static final int TAMANHO_MAXIMO_CONTENT_TYPE = 150;
    private static final String CONTENT_TYPE_PADRAO = "application/octet-stream";

    private final AnexoRepository repository;
    private final ObrigacaoService obrigacaoService;
    private final ArmazenamentoArquivos armazenamento;

    public AnexoService(AnexoRepository repository, ObrigacaoService obrigacaoService,
            ArmazenamentoArquivos armazenamento) {
        this.repository = repository;
        this.obrigacaoService = obrigacaoService;
        this.armazenamento = armazenamento;
    }

    /** Grava o arquivo em disco e os metadados no banco; se o banco falhar, remove o arquivo para não deixar órfão. */
    @Transactional
    public Anexo enviar(Long obrigacaoId, MultipartFile arquivo) {
        Obrigacao obrigacao = obrigacaoService.buscarPorId(obrigacaoId);
        obrigacao.exigirAnexosEditaveis();
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ArquivoInvalidoException("O arquivo enviado está vazio.");
        }
        String nomeOriginal = limparNome(arquivo.getOriginalFilename());
        String nomeArmazenado = gravar(arquivo, nomeOriginal);
        try {
            return repository.save(new Anexo(obrigacao, nomeOriginal, nomeArmazenado,
                    contentTypeDe(arquivo), arquivo.getSize()));
        } catch (RuntimeException e) {
            armazenamento.remover(nomeArmazenado);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<Anexo> listar(Long obrigacaoId) {
        obrigacaoService.buscarPorId(obrigacaoId);
        return repository.findAllByObrigacaoIdOrderByIdAsc(obrigacaoId);
    }

    @Transactional(readOnly = true)
    public ArquivoAnexo baixar(Long obrigacaoId, Long anexoId) {
        Anexo anexo = repository.findByIdAndObrigacaoId(anexoId, obrigacaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Anexo", anexoId));
        return new ArquivoAnexo(anexo, armazenamento.carregar(anexo.getNomeArmazenado()));
    }

    /**
     * Exclui o anexo. O arquivo só é removido do armazenamento depois que a exclusão do registro é confirmada: se a
     * remoção do arquivo falhar, sobra um arquivo órfão (inofensivo), nunca um registro apontando para um arquivo
     * que não existe.
     */
    @Transactional
    public void excluir(Long obrigacaoId, Long anexoId) {
        Anexo anexo = repository.findByIdAndObrigacaoId(anexoId, obrigacaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Anexo", anexoId));
        anexo.getObrigacao().exigirAnexosEditaveis();
        repository.delete(anexo);
        removerArquivoAposCommit(anexo.getNomeArmazenado());
    }

    private void removerArquivoAposCommit(String nomeArmazenado) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            removerArquivo(nomeArmazenado);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                removerArquivo(nomeArmazenado);
            }
        });
    }

    private void removerArquivo(String nomeArmazenado) {
        try {
            armazenamento.remover(nomeArmazenado);
        } catch (ArmazenamentoException e) {
            LOG.warn("Anexo excluído, mas o arquivo {} ficou no armazenamento.", nomeArmazenado, e);
        }
    }

    private String gravar(MultipartFile arquivo, String nomeOriginal) {
        try (InputStream conteudo = arquivo.getInputStream()) {
            return armazenamento.salvar(conteudo, nomeOriginal);
        } catch (IOException e) {
            throw new ArmazenamentoException("Falha ao ler o arquivo enviado.", e);
        }
    }

    private String limparNome(String nome) {
        String limpo = nome == null ? "" : nome.substring(Math.max(nome.lastIndexOf('/'), nome.lastIndexOf('\\')) + 1)
                .trim();
        if (limpo.isEmpty()) {
            limpo = "arquivo";
        }
        return limpo.length() > TAMANHO_MAXIMO_NOME ? limpo.substring(0, TAMANHO_MAXIMO_NOME) : limpo;
    }

    private String contentTypeDe(MultipartFile arquivo) {
        String tipo = arquivo.getContentType();
        if (tipo == null || tipo.isBlank()) {
            return CONTENT_TYPE_PADRAO;
        }
        return tipo.length() > TAMANHO_MAXIMO_CONTENT_TYPE ? tipo.substring(0, TAMANHO_MAXIMO_CONTENT_TYPE) : tipo;
    }
}
