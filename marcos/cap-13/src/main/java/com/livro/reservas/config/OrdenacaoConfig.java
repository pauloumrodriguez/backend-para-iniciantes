package com.livro.reservas.config;

import java.util.List;
import java.util.Set;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.livro.reservas.comum.OrdenavelPor;
import com.livro.reservas.exception.ErroDeCampo;
import com.livro.reservas.exception.Problemas;

/** Aplica @OrdenavelPor: recusa campos fora da lista e acrescenta o id. */
@Configuration
@Order(Ordered.HIGHEST_PRECEDENCE)
class OrdenacaoConfig implements WebMvcConfigurer {

    private final PageableHandlerMethodArgumentResolver padrao;

    OrdenacaoConfig(PageableHandlerMethodArgumentResolver padrao) {
        this.padrao = padrao;
    }

    @Override
    public void addArgumentResolvers(
            List<HandlerMethodArgumentResolver> resolvedores) {
        resolvedores.add(new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter p) {
                return p.hasParameterAnnotation(OrdenavelPor.class);
            }

            @Override
            public Object resolveArgument(MethodParameter p,
                    ModelAndViewContainer m, NativeWebRequest req,
                    WebDataBinderFactory f) {
                Pageable pedido = padrao.resolveArgument(p, m, req, f);
                var aceitos = p.getParameterAnnotation(OrdenavelPor.class)
                        .value();
                return comDesempate(pedido, Set.of(aceitos), aceitos);
            }
        });
    }

    /** Lista de ordenação da rota, com o id como desempate. */
    private static Pageable comDesempate(Pageable pedido, Set<String> lista,
            String[] aceitos) {
        for (Sort.Order ordem : pedido.getSort()) {
            if (!lista.contains(ordem.getProperty())) {
                var erro = new ErroDeCampo("sort", "aceita apenas "
                        + String.join(" ou ", aceitos));
                throw new ErrorResponseException(HttpStatus.BAD_REQUEST,
                        Problemas.requisicaoInvalida(List.of(erro)), null);
            }
        }
        Sort.Direction direcao =
                pedido.getSort().iterator().next().getDirection();
        return PageRequest.of(pedido.getPageNumber(), pedido.getPageSize(),
                pedido.getSort().and(Sort.by(direcao, "id")));
    }
}
