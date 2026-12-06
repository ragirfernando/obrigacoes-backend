package br.com.player.obrigacoes.shared.exception;

/** Combinação inválida de parâmetros de filtro de uma listagem (HTTP 400, com o campo no mapa {@code erros}). */
public class FiltroInvalidoException extends CampoInvalidoException {

    public FiltroInvalidoException(String campo, String mensagem) {
        super(campo, mensagem);
    }
}
