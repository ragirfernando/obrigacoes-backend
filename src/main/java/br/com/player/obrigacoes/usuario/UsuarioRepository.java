package br.com.player.obrigacoes.usuario;

import br.com.player.obrigacoes.shared.domain.Situacao;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    List<Usuario> findAllByOrderByIdAsc();

    List<Usuario> findAllBySituacaoOrderByIdAsc(Situacao situacao);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);
}
