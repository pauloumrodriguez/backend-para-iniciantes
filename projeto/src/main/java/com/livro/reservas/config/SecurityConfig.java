package com.livro.reservas.config;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.livro.reservas.security.JwtAuthenticationFilter;
import com.livro.reservas.security.JwtProperties;
import com.livro.reservas.security.JwtService;
import com.livro.reservas.security.ProblemDetailAccessDeniedHandler;
import com.livro.reservas.security.ProblemDetailAuthenticationEntryPoint;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(JwtProperties.class)
class SecurityConfig {

    /** Porta de gestão (8081): sondas e métricas; o resto, ninguém. */
    @Bean
    @Order(1)
    SecurityFilterChain gestao(HttpSecurity http) throws Exception {
        return http
                .securityMatcher(EndpointRequest.toAnyEndpoint())
                .csrf(x -> x.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(
                        SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(r -> r
                        .requestMatchers(EndpointRequest.to("health",
                                "prometheus")).permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain cadeiaDeFiltros(HttpSecurity http, JwtService jwt,
            UserDetailsService usuarios,
            ProblemDetailAuthenticationEntryPoint naoAutenticado,
            ProblemDetailAccessDeniedHandler acessoNegado) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable())
            .logout(logout -> logout.disable())
            .sessionManagement(sessao -> sessao
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(rotas -> rotas
                .requestMatchers(POST, "/api/v1/auth/registrar",
                                       "/api/v1/auth/login").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**",
                                 "/swagger-ui.html").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/v1/usuarios/**").hasRole("ADMIN")
                .requestMatchers(GET, "/api/v1/reservas").hasRole("ADMIN")
                .anyRequest().authenticated())
            .exceptionHandling(erros -> erros
                .authenticationEntryPoint(naoAutenticado)
                .accessDeniedHandler(acessoNegado))
            .addFilterBefore(
                new JwtAuthenticationFilter(jwt, usuarios),
                UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();          // custo 10
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService usuarios,
            PasswordEncoder senhas) {
        var provedor = new DaoAuthenticationProvider(usuarios);
        provedor.setPasswordEncoder(senhas);
        // conta desativada só é revelada a quem acertou a senha
        provedor.setPreAuthenticationChecks(usuario -> { });
        provedor.setPostAuthenticationChecks(
                new AccountStatusUserDetailsChecker());
        return new ProviderManager(provedor);
    }
}
