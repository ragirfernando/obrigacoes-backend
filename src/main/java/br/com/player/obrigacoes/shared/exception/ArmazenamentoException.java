package br.com.player.obrigacoes.shared.exception;

/** Falha ao gravar, ler ou remover um arquivo no armazenamento. Resulta em HTTP 500. */
public class ArmazenamentoException extends RuntimeException {

    public ArmazenamentoException(String mensagem) {
        super(mensagem);
    }

    public ArmazenamentoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
