package br.com.player.obrigacoes.obrigacao;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * O EntityGraph carrega empresa e responsável junto, pois open-in-view está desligado. Como as duas associações são
 * ManyToOne, a paginação continua sendo feita no banco (sem paginação em memória).
 */
public interface ObrigacaoRepository extends JpaRepository<Obrigacao, Long>, JpaSpecificationExecutor<Obrigacao> {

    @Override
    @EntityGraph(attributePaths = {"empresa", "responsavel"})
    Optional<Obrigacao> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"empresa", "responsavel"})
    Page<Obrigacao> findAll(Specification<Obrigacao> spec, Pageable pageable);
}
