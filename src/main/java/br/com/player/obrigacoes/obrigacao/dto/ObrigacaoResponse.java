package br.com.player.obrigacoes.obrigacao.dto;

import br.com.player.obrigacoes.obrigacao.Obrigacao;
import br.com.player.obrigacoes.obrigacao.StatusObrigacao;
import java.time.Instant;
import java.time.LocalDate;

public record ObrigacaoResponse(
        Long id,
        String titulo,
        String descricao,
        LocalDate dataVencimento,
        StatusObrigacao status,
        EmpresaResumo empresa,
        ResponsavelResumo responsavel,
        Instant criadoEm,
        Instant atualizadoEm) {

    public record EmpresaResumo(Long id, String razaoSocial) {
    }

    public record ResponsavelResumo(Long id, String nome) {
    }

    public static ObrigacaoResponse from(Obrigacao obrigacao) {
        return new ObrigacaoResponse(
                obrigacao.getId(),
                obrigacao.getTitulo(),
                obrigacao.getDescricao(),
                obrigacao.getDataVencimento(),
                obrigacao.getStatus(),
                new EmpresaResumo(obrigacao.getEmpresa().getId(), obrigacao.getEmpresa().getRazaoSocial()),
                new ResponsavelResumo(obrigacao.getResponsavel().getId(), obrigacao.getResponsavel().getNome()),
                obrigacao.getCriadoEm(),
                obrigacao.getAtualizadoEm());
    }
}
