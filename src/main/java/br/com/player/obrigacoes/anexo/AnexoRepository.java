package br.com.player.obrigacoes.anexo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnexoRepository extends JpaRepository<Anexo, Long> {

    List<Anexo> findAllByObrigacaoIdOrderByIdAsc(Long obrigacaoId);

    /** Garante que o anexo pertence à obrigação informada na URL. */
    Optional<Anexo> findByIdAndObrigacaoId(Long id, Long obrigacaoId);
}
