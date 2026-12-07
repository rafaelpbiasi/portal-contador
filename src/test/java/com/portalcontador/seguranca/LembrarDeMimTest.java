package com.portalcontador.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import jakarta.servlet.http.Cookie;

class LembrarDeMimTest {

    /** Simula uma subida do servidor: a senha é codificada de novo, com outro salt. */
    private static LembrarDeMim subir(String senha) {
        UserDetailsService uds = new InMemoryUserDetailsManager(User.withUsername("ana")
                .password(PasswordEncoderFactories.createDelegatingPasswordEncoder().encode(senha))
                .roles("USUARIO").build());
        LembrarDeMim s = new LembrarDeMim("chave", uds, senha);
        s.setAlwaysRemember(true);
        s.setCookieName("portal-lembrar");
        return s;
    }

    private static Cookie cookieDoLogin(LembrarDeMim servidor) {
        MockHttpServletResponse resp = new MockHttpServletResponse();
        servidor.loginSuccess(new MockHttpServletRequest(), resp,
                UsernamePasswordAuthenticationToken.authenticated("ana", null, java.util.List.of()));
        return resp.getCookie("portal-lembrar");
    }

    @Test
    void cookieContinuaValendoDepoisDeReiniciar() {
        Cookie cookie = cookieDoLogin(subir("senha-forte"));
        assertThat(cookie).isNotNull();

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setCookies(cookie);
        var auth = subir("senha-forte").autoLogin(req, new MockHttpServletResponse());

        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("ana");
    }

    @Test
    void trocarASenhaInvalidaOsCookiesAntigos() {
        Cookie cookie = cookieDoLogin(subir("senha-antiga"));

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setCookies(cookie);
        assertThat(subir("senha-nova").autoLogin(req, new MockHttpServletResponse())).isNull();
    }
}
