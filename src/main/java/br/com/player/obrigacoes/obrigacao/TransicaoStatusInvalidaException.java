package br.com.player.obrigacoes.obrigacao;

import br.com.player.obrigacoes.shared.exception.RegraNegocioException;

public class TransicaoStatusInvalidaException extends RegraNegocioException {

    public TransicaoStatusInvalidaException(String mensagem) {
        super(mensagem);
    }
}
