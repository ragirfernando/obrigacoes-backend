package br.com.player.obrigacoes.obrigacao;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** O EntityGraph carrega empresa e responsável junto, pois open-in-view está desligado. */
public interface ObrigacaoRepository extends JpaRepository<Obrigacao, Long> {

    @Override
    @EntityGraph(attributePaths = {"empresa", "responsavel"})
    Optional<Obrigacao> findById(Long id);

    @EntityGraph(attributePaths = {"empresa", "responsavel"})
    List<Obrigacao> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = {"empresa", "responsavel"})
    List<Obrigacao> findAllByStatusOrderByIdAsc(StatusObrigacao status);
}
