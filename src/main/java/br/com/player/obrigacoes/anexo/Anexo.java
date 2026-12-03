package br.com.player.obrigacoes.anexo;

import br.com.player.obrigacoes.obrigacao.Obrigacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "anexo")
public class Anexo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "obrigacao_id", nullable = false)
    private Obrigacao obrigacao;

    @Column(name = "nome_original", nullable = false)
    private String nomeOriginal;

    @Column(name = "nome_armazenado", nullable = false, unique = true)
    private String nomeArmazenado;

    @Column(name = "content_type", nullable = false, length = 150)
    private String contentType;

    @Column(name = "tamanho_bytes", nullable = false)
    private long tamanhoBytes;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected Anexo() {
    }

    public Anexo(Obrigacao obrigacao, String nomeOriginal, String nomeArmazenado, String contentType,
            long tamanhoBytes) {
        this.obrigacao = obrigacao;
        this.nomeOriginal = nomeOriginal;
        this.nomeArmazenado = nomeArmazenado;
        this.contentType = contentType;
        this.tamanhoBytes = tamanhoBytes;
    }

    public Long getId() {
        return id;
    }

    public Obrigacao getObrigacao() {
        return obrigacao;
    }

    public String getNomeOriginal() {
        return nomeOriginal;
    }

    public String getNomeArmazenado() {
        return nomeArmazenado;
    }

    public String getContentType() {
        return contentType;
    }

    public long getTamanhoBytes() {
        return tamanhoBytes;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Anexo outro)) {
            return false;
        }
        return id != null && Objects.equals(id, outro.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
