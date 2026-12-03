package br.com.player.obrigacoes.shared.exception;

/** Arquivo enviado não pode ser aceito (por exemplo, vazio). Resulta em HTTP 400. */
public class ArquivoInvalidoException extends RuntimeException {

    public ArquivoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
