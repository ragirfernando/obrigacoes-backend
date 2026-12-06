package br.com.player.obrigacoes.shared.exception;

/** Valor inválido em um campo específico (resultado HTTP 400, com o campo no mapa {@code erros}). */
public class CampoInvalidoException extends RuntimeException {

    private final String campo;

    public CampoInvalidoException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
