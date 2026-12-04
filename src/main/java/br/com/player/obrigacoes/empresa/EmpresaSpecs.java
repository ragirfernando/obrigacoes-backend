package br.com.player.obrigacoes.empresa;

import br.com.player.obrigacoes.empresa.dto.EmpresaFiltro;
import br.com.player.obrigacoes.shared.domain.Situacao;
import br.com.player.obrigacoes.shared.persistence.Criterios;
import java.time.LocalDate;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.data.jpa.domain.Specification;

/**
 * Critérios da listagem de empresas. Cada método devolve {@code null} quando o filtro não foi informado, e
 * {@link #doFiltro} combina com AND apenas os informados (nenhum informado = todas as empresas).
 */
final class EmpresaSpecs {

    private EmpresaSpecs() {
    }

    static Specification<Empresa> doFiltro(EmpresaFiltro filtro) {
        return Specification.allOf(Stream.of(
                        razaoSocialContem(filtro.razaoSocial()),
                        emailContem(filtro.email()),
                        cnpjContem(filtro.cnpj()),
                        situacao(filtro.situacao()),
                        criadoDesde(filtro.criadoEmDe()),
                        criadoAte(filtro.criadoEmAte()))
                .filter(Objects::nonNull)
                .toList());
    }

    static Specification<Empresa> razaoSocialContem(String razaoSocial) {
        return Criterios.vazio(razaoSocial) ? null : (raiz, consulta, cb) ->
                cb.like(cb.lower(raiz.get("razaoSocial")), Criterios.padraoContem(razaoSocial), Criterios.ESCAPE);
    }

    static Specification<Empresa> emailContem(String email) {
        return Criterios.vazio(email) ? null : (raiz, consulta, cb) ->
                cb.like(cb.lower(raiz.get("email")), Criterios.padraoContem(email), Criterios.ESCAPE);
    }

    /** O CNPJ é gravado só com dígitos, então a máscara digitada é descartada; sem dígitos, o filtro é ignorado. */
    static Specification<Empresa> cnpjContem(String cnpj) {
        String digitos = Criterios.somenteDigitos(cnpj);
        return digitos == null ? null : (raiz, consulta, cb) ->
                cb.like(raiz.get("cnpj"), Criterios.padraoContem(digitos), Criterios.ESCAPE);
    }

    static Specification<Empresa> situacao(Situacao situacao) {
        return situacao == null ? null : (raiz, consulta, cb) -> cb.equal(raiz.get("situacao"), situacao);
    }

    static Specification<Empresa> criadoDesde(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) ->
                cb.greaterThanOrEqualTo(raiz.get("criadoEm"), Criterios.inicioDoDia(data));
    }

    static Specification<Empresa> criadoAte(LocalDate data) {
        return data == null ? null : (raiz, consulta, cb) ->
                cb.lessThan(raiz.get("criadoEm"), Criterios.inicioDoDiaSeguinte(data));
    }
}
