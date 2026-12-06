package br.com.player.obrigacoes.obrigacao;

import br.com.player.obrigacoes.empresa.Empresa;
import br.com.player.obrigacoes.shared.exception.CampoInvalidoException;
import br.com.player.obrigacoes.shared.exception.RegraNegocioException;
import br.com.player.obrigacoes.usuario.Usuario;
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
import java.time.LocalDate;
import java.util.Objects;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "obrigacao")
public class Obrigacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(columnDefinition = "TEXT")
    private String descricao;

    @Column(name = "data_vencimento", nullable = false)
    private LocalDate dataVencimento;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private StatusObrigacao status = StatusObrigacao.PENDENTE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsavel_id", nullable = false)
    private Usuario responsavel;

    @CreationTimestamp
    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @UpdateTimestamp
    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected Obrigacao() {
    }

    /**
     * Toda obrigação nasce Pendente, vence hoje ou depois e só pode ser vinculada a empresa e usuário ativos.
     * {@code hoje} vem do relógio da aplicação, para a regra ser testável.
     */
    public Obrigacao(String titulo, String descricao, LocalDate dataVencimento, Empresa empresa,
            Usuario responsavel, LocalDate hoje) {
        exigirVencimentoAPartirDe(dataVencimento, hoje);
        exigirEmpresaAtiva(empresa);
        exigirResponsavelAtivo(responsavel);
        this.titulo = titulo;
        this.descricao = descricao;
        this.dataVencimento = dataVencimento;
        this.empresa = empresa;
        this.responsavel = responsavel;
    }

    /**
     * Edita os dados da obrigação. Vencimento, empresa e responsável só são validados quando são trocados: um novo
     * vencimento precisa ser hoje ou depois, como no cadastro, e uma nova empresa ou um novo responsável precisam estar
     * ativos. Assim uma obrigação já vencida, ou cujo vínculo ficou inativo, ainda pode ter os outros dados corrigidos
     * sem inventar um vencimento novo. Não altera o status.
     */
    public void atualizar(String titulo, String descricao, LocalDate dataVencimento, Empresa empresa,
            Usuario responsavel, LocalDate hoje) {
        if (status == StatusObrigacao.CONCLUIDA) {
            throw new RegraNegocioException("Obrigação concluída não pode ser editada.");
        }
        if (!dataVencimento.equals(this.dataVencimento)) {
            exigirVencimentoAPartirDe(dataVencimento, hoje);
        }
        if (!this.empresa.equals(empresa)) {
            exigirEmpresaAtiva(empresa);
        }
        if (!this.responsavel.equals(responsavel)) {
            exigirResponsavelAtivo(responsavel);
        }
        this.titulo = titulo;
        this.descricao = descricao;
        this.dataVencimento = dataVencimento;
        this.empresa = empresa;
        this.responsavel = responsavel;
    }

    /** Avança o status seguindo o fluxo Pendente → Em andamento → Concluída, sem retorno. */
    public void alterarStatus(StatusObrigacao destino) {
        if (status == StatusObrigacao.CONCLUIDA) {
            throw new TransicaoStatusInvalidaException(
                    "Obrigação concluída não pode ter o status alterado.");
        }
        if (!status.podeAvancarPara(destino)) {
            throw new TransicaoStatusInvalidaException(String.format(
                    "Transição de status inválida: de %s para %s. O fluxo permitido é "
                            + "Pendente → Em andamento → Concluída, sem retornar a estados anteriores.",
                    status.getDescricao(), destino == null ? "(vazio)" : destino.getDescricao()));
        }
        this.status = destino;
    }

    /** Obrigação concluída é imutável: seus anexos ficam preservados, sem novos envios nem exclusões. */
    public void exigirAnexosEditaveis() {
        if (status == StatusObrigacao.CONCLUIDA) {
            throw new RegraNegocioException("Obrigação concluída não pode ter anexos enviados ou excluídos.");
        }
    }

    private static void exigirVencimentoAPartirDe(LocalDate dataVencimento, LocalDate hoje) {
        if (dataVencimento.isBefore(hoje)) {
            throw new CampoInvalidoException("dataVencimento", "A data de vencimento não pode ser anterior a hoje");
        }
    }

    private static void exigirEmpresaAtiva(Empresa empresa) {
        if (!empresa.isAtiva()) {
            throw new RegraNegocioException("Empresa inativa não pode ser vinculada a uma obrigação.");
        }
    }

    private static void exigirResponsavelAtivo(Usuario responsavel) {
        if (!responsavel.isAtivo()) {
            throw new RegraNegocioException("Usuário inativo não pode ser responsável por uma obrigação.");
        }
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public LocalDate getDataVencimento() {
        return dataVencimento;
    }

    public StatusObrigacao getStatus() {
        return status;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public Usuario getResponsavel() {
        return responsavel;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Obrigacao outra)) {
            return false;
        }
        return id != null && Objects.equals(id, outra.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
