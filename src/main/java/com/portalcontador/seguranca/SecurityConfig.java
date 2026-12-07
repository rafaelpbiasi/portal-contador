package com.portalcontador.seguranca;

import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices.RememberMeTokenAlgorithm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portalcontador.config.AppProperties;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Login de usuário único (dados em variáveis de ambiente).
 *
 * <ul>
 * <li>Sessão em memória + cookie "lembrar de mim" assinado. No Cloud Run a instância pode ser desligada quando
 * ninguém usa; o cookie refaz o login sozinho na próxima visita.</li>
 * <li>Proteção contra CSRF pelo cabeçalho {@code X-Portal}: navegadores não deixam outro site enviar cabeçalho
 * personalizado sem CORS, e este app não libera CORS.</li>
 * <li>Limite de tentativas de login por IP ({@link LimiteDeLogin}).</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(AppProperties properties, PasswordEncoder encoder) {
        AppProperties.Auth auth = properties.auth();
        if (auth.usuario().isBlank() || auth.senha().isBlank()) {
            throw new IllegalStateException("Defina APP_USUARIO e APP_SENHA.");
        }
        return new InMemoryUserDetailsManager(User.withUsername(auth.usuario())
                .password(encoder.encode(auth.senha()))
                .roles("USUARIO")
                .build());
    }

    @Bean
    TokenBasedRememberMeServices rememberMeServices(AppProperties properties, UserDetailsService uds) {
        AppProperties.Auth auth = properties.auth();
        if (auth.chaveLembrar().isBlank()) {
            throw new IllegalStateException("Defina APP_CHAVE_LEMBRAR (texto aleatório e longo).");
        }
        TokenBasedRememberMeServices services =
                new TokenBasedRememberMeServices(auth.chaveLembrar(), uds, RememberMeTokenAlgorithm.SHA256);
        services.setAlwaysRemember(true);
        services.setTokenValiditySeconds((int) auth.lembrarPor().toSeconds());
        services.setCookieName("portal-lembrar");
        return services;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, TokenBasedRememberMeServices rememberMe,
            LimiteDeLogin limite, ObjectMapper json) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .addFilterBefore(new CabecalhoAntiCsrfFilter(limite), LogoutFilter.class)
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/login", "/api/health").permitAll()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .formLogin(f -> f
                .loginProcessingUrl("/api/login")
                .usernameParameter("usuario")
                .passwordParameter("senha")
                .successHandler((req, res, autenticacao) -> {
                    limite.registrarSucesso(req.getRemoteAddr());
                    escreverJson(res, json, HttpStatus.OK, Map.of("usuario", autenticacao.getName()));
                })
                .failureHandler((req, res, erro) -> {
                    limite.registrarFalha(req.getRemoteAddr());
                    escreverJson(res, json, HttpStatus.UNAUTHORIZED, Map.of("erro", "Usuário ou senha inválidos."));
                }))
            .rememberMe(r -> r.rememberMeServices(rememberMe))
            .logout(l -> l
                .logoutUrl("/api/logout")
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                .deleteCookies("JSESSIONID", "portal-lembrar"))
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }

    private static void escreverJson(HttpServletResponse res, ObjectMapper json, HttpStatus status, Object corpo)
            throws java.io.IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        json.writeValue(res.getWriter(), corpo);
    }
}
