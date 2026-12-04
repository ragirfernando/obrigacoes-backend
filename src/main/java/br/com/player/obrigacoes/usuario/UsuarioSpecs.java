package br.com.player.obrigacoes.usuario;

import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.persistence.Criterios;
import br.com.player.obrigacoes.usuario.dto.UsuarioFiltro;
import java.time.LocalDate;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.data.jpa.domain.Specification;

/**
 * Critérios da listagem de usuários. Cada método devolve {@code null} quando o filtro não foi informado, e
 * {@link #doFiltro} combina com AND apenas os informados (nenhum informado = todos os usuários).
 */
final class UsuarioSpecs {

    private UsuarioSpecs() {
    }

    static Specification<Usuario> doFiltro(UsuarioFiltro filtro) {
        return Specification.allOf(Stream.of(
                        situacao(filtro.situacao()),
                        nomeContem(filtro.nome()),
                        emailContem(filtro.email()),
                        criadoDesde(filtro.criadoEmDe()),
                        criadoAte(filtro.criadoEmAte()))
                .filter(Objects::nonNull)
                .toList());
    }

    static Specification<Usuario> situacao(Situacao situacao) {
        return situacao == null ? null : (raiz, consulta, cb) -> cb.equal(raiz.get("situacao"), situacao);
    }

    static Specification<Usuario> nomeContem(String nome) {
        return Criterios.vazio(nome) ? null : (raiz, consulta, cb) ->
                cb.like(cb.lower(raiz.get("nome")), Criterios.padraoContem(nome), Criterios.ESCAPE);
    }

    static Specification<Usuario> emailContem(String email) {
        return Criterios.vazio(email) ? null : (raiz, consulta, cb) ->
                cb.like(cb.lower(raiz.get("email")), Criterios.padraoContem(email), Criterios.ESCAPE);
    }

    static Specification<Usuario> criadoDesde(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) ->
                cb.greaterThanOrEqualTo(raiz.get("criadoEm"), Criterios.inicioDoDia(data));
    }

    static Specification<Usuario> criadoAte(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) ->
                cb.lessThan(raiz.get("criadoEm"), Criterios.inicioDoDiaSeguinte(data));
    }
}
