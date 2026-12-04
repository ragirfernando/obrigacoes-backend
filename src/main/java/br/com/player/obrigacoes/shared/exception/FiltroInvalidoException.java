package br.com.player.obrigacoes.shared.exception;

/**
 * Combinação inválida de parâmetros de filtro de uma listagem (resultado HTTP 400, com o campo no mapa
 * {@code erros}).
 */
public class FiltroInvalidoException extends RuntimeException {

    private final String campo;

    public FiltroInvalidoException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
