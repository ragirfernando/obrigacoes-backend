package br.com.player.obrigacoes.shared.exception;

/** Violação de uma regra de negócio do domínio (resultado HTTP 422). */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
