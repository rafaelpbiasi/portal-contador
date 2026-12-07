package com.portalcontador.seguranca;

import java.io.IOException;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import com.portalcontador.coleta.ColetaController;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Exige o cabeçalho {@code X-Portal: 1} em toda chamada que altera algo em /api (POST, PUT, PATCH, DELETE).
 * Também barra o login de um IP que errou a senha muitas vezes.
 */
class CabecalhoAntiCsrfFilter extends OncePerRequestFilter {

    static final String CABECALHO = "X-Portal";
    private static final Set<String> METODOS_SEGUROS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final LimiteDeLogin limite;

    CabecalhoAntiCsrfFilter(LimiteDeLogin limite) {
        this.limite = limite;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !uri.startsWith("/api/")
                || METODOS_SEGUROS.contains(request.getMethod())
                // Chamada do Cloud Scheduler, protegida por token próprio (ColetaController).
                || uri.equals(ColetaController.ROTA_AGENDADA);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!"1".equals(request.getHeader(CABECALHO))) {
            response.sendError(HttpStatus.FORBIDDEN.value(), "Cabeçalho X-Portal ausente");
            return;
        }
        if ("/api/login".equals(request.getRequestURI()) && limite.bloqueado(request.getRemoteAddr())) {
            response.sendError(HttpStatus.TOO_MANY_REQUESTS.value(), "Muitas tentativas. Aguarde alguns minutos.");
            return;
        }
        chain.doFilter(request, response);
    }
}
