package com.livro.reservas.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import com.livro.reservas.comum.IdDaRequisicaoFilter;

import jakarta.servlet.DispatcherType;

@Configuration
class ObservabilidadeConfig {

    /** Antes de todos os filtros, inclusive os do Spring Security. */
    @Bean
    FilterRegistrationBean<IdDaRequisicaoFilter> idDaRequisicao() {
        var registro = new FilterRegistrationBean<>(new IdDaRequisicaoFilter());
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registro.setDispatcherTypes(DispatcherType.REQUEST,
                DispatcherType.ERROR);
        return registro;
    }
}
