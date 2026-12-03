package br.com.player.obrigacoes.empresa;

import br.com.player.obrigacoes.shared.domain.Situacao;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {

    List<Empresa> findAllByOrderByIdAsc();

    List<Empresa> findAllBySituacaoOrderByIdAsc(Situacao situacao);

    boolean existsByCnpj(String cnpj);

    boolean existsByCnpjAndIdNot(String cnpj, Long id);
}
