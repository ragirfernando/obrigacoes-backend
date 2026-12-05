package br.com.player.obrigacoes.obrigacao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Registro imutável de uma mudança de status. A obrigação guarda só o status atual; o histórico guarda quando cada
 * etapa do fluxo aconteceu. Na criação, {@code statusAnterior} é nulo.
 */
@Entity
@Table(name = "obrigacao_status_historico")
public class HistoricoStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "obrigacao_id", nullable = false, updatable = false)
    private Obrigacao obrigacao;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status_anterior", length = 20, updatable = false)
    private StatusObrigacao statusAnterior;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status_novo", nullable = false, length = 20, updatable = false)
    private StatusObrigacao statusNovo;

    @CreationTimestamp
    @Column(name = "alterado_em", nullable = false, updatable = false)
    private Instant alteradoEm;

    protected HistoricoStatus() {
    }

    private HistoricoStatus(Obrigacao obrigacao, StatusObrigacao statusAnterior, StatusObrigacao statusNovo) {
        this.obrigacao = obrigacao;
        this.statusAnterior = statusAnterior;
        this.statusNovo = statusNovo;
    }

    /** Registro da criação: a obrigação nasce no status em que está agora (Pendente). */
    public static HistoricoStatus criacao(Obrigacao obrigacao) {
        return new HistoricoStatus(obrigacao, null, obrigacao.getStatus());
    }

    public static HistoricoStatus transicao(Obrigacao obrigacao, StatusObrigacao de, StatusObrigacao para) {
        return new HistoricoStatus(obrigacao, de, para);
    }

    public Long getId() {
        return id;
    }

    public Obrigacao getObrigacao() {
        return obrigacao;
    }

    public StatusObrigacao getStatusAnterior() {
        return statusAnterior;
    }

    public StatusObrigacao getStatusNovo() {
        return statusNovo;
    }

    public Instant getAlteradoEm() {
        return alteradoEm;
    }
}
