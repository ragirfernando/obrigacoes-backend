package br.com.player.obrigacoes.shared.storage;

import java.io.InputStream;
import org.springframework.core.io.Resource;

/** Abstração do armazenamento de arquivos, para permitir trocar o disco local por S3/MinIO. */
public interface ArmazenamentoArquivos {

    /** Grava o conteúdo e devolve o nome com que o arquivo foi armazenado. */
    String salvar(InputStream conteudo, String nomeOriginal);

    Resource carregar(String nomeArmazenado);

    void remover(String nomeArmazenado);
}
