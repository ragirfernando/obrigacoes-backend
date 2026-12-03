package br.com.player.obrigacoes.shared.storage;

import br.com.player.obrigacoes.shared.exception.ArmazenamentoException;
import br.com.player.obrigacoes.shared.exception.RecursoNaoEncontradoException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Armazena os arquivos em disco (volume Docker em produção). O nome gravado é um UUID, nunca o nome enviado pelo
 * cliente, o que evita colisões e path traversal.
 */
@Component
public class ArmazenamentoLocal implements ArmazenamentoArquivos {

    private static final Pattern EXTENSAO_SEGURA = Pattern.compile("[a-z0-9]{1,10}");

    private final Path raiz;

    public ArmazenamentoLocal(@Value("${app.storage.upload-dir}") String diretorio) {
        this.raiz = Paths.get(diretorio).toAbsolutePath().normalize();
        try {
            Files.createDirectories(raiz);
        } catch (IOException e) {
            throw new ArmazenamentoException("Não foi possível criar o diretório de uploads: " + raiz, e);
        }
    }

    @Override
    public String salvar(InputStream conteudo, String nomeOriginal) {
        String nomeArmazenado = UUID.randomUUID() + extensaoDe(nomeOriginal);
        try {
            Files.copy(conteudo, resolver(nomeArmazenado));
        } catch (IOException e) {
            throw new ArmazenamentoException("Falha ao gravar o arquivo no armazenamento.", e);
        }
        return nomeArmazenado;
    }

    @Override
    public Resource carregar(String nomeArmazenado) {
        Path arquivo = resolver(nomeArmazenado);
        if (!Files.isReadable(arquivo)) {
            throw new RecursoNaoEncontradoException("Arquivo não encontrado no armazenamento.");
        }
        return new FileSystemResource(arquivo);
    }

    @Override
    public void remover(String nomeArmazenado) {
        try {
            Files.deleteIfExists(resolver(nomeArmazenado));
        } catch (IOException e) {
            throw new ArmazenamentoException("Falha ao remover o arquivo do armazenamento.", e);
        }
    }

    private Path resolver(String nomeArmazenado) {
        Path arquivo = raiz.resolve(nomeArmazenado).normalize();
        if (!arquivo.startsWith(raiz) || arquivo.equals(raiz)) {
            throw new ArmazenamentoException("Caminho de arquivo inválido.");
        }
        return arquivo;
    }

    private String extensaoDe(String nomeOriginal) {
        if (nomeOriginal == null) {
            return "";
        }
        int ponto = nomeOriginal.lastIndexOf('.');
        if (ponto < 0) {
            return "";
        }
        String extensao = nomeOriginal.substring(ponto + 1).toLowerCase(Locale.ROOT);
        return EXTENSAO_SEGURA.matcher(extensao).matches() ? "." + extensao : "";
    }
}
