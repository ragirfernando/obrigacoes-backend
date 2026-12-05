package br.com.player.obrigacoes.obrigacao;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoricoStatusRepository extends JpaRepository<HistoricoStatus, Long> {

    /** Em ordem cronológica; o id desempata registros gravados no mesmo instante. */
    List<HistoricoStatus> findAllByObrigacaoIdOrderByAlteradoEmAscIdAsc(Long obrigacaoId);
}
