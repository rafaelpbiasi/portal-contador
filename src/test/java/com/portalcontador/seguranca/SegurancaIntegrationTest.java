package com.portalcontador.seguranca;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SegurancaIntegrationTest {

    @Autowired
    MockMvc mvc;

    private static MockHttpServletRequestBuilder login(String senha, String ip) {
        return post("/api/login")
                .header("X-Portal", "1")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("usuario", "teste")
                .param("senha", senha)
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                });
    }

    @Test
    void apiSemLoginResponde401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/reforma/linha-do-tempo")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthEhPublico() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    @Test
    void loginComSenhaCertaDevolveUsuarioECookieLembrar() throws Exception {
        mvc.perform(login("senha-de-teste", "10.0.0.1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("teste"))
                .andExpect(cookie().exists("portal-lembrar"));
    }

    @Test
    void loginComSenhaErradaResponde401() throws Exception {
        mvc.perform(login("errada", "10.0.0.2")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginSemCabecalhoEhBarrado() throws Exception {
        mvc.perform(post("/api/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("usuario", "teste")
                .param("senha", "senha-de-teste"))
                .andExpect(status().isForbidden());
    }

    @Test
    void bloqueiaIpDepoisDeMuitasFalhas() throws Exception {
        for (int i = 0; i < LimiteDeLogin.MAX_FALHAS; i++) {
            mvc.perform(login("errada", "10.0.0.3")).andExpect(status().isUnauthorized());
        }
        mvc.perform(login("senha-de-teste", "10.0.0.3")).andExpect(status().isTooManyRequests());
        mvc.perform(login("senha-de-teste", "10.0.0.4")).andExpect(status().isOk());
    }

    @Test
    void meComLoginMostraSeIaEstaLigada() throws Exception {
        mvc.perform(get("/api/me").with(user("teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("teste"))
                .andExpect(jsonPath("$.iaHabilitada").value(false));
    }

    @Test
    void postNaApiSemCabecalhoEhBarradoMesmoLogado() throws Exception {
        mvc.perform(post("/api/sql/explicar").with(user("teste"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"script\":\"select 1\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sqlSemChaveDeIaResponde503() throws Exception {
        mvc.perform(post("/api/sql/explicar").with(user("teste"))
                .header("X-Portal", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"script\":\"select 1\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.erro").exists());
    }

    @Test
    void sqlValidaCampos() throws Exception {
        mvc.perform(post("/api/sql/gerar").with(user("teste"))
                .header("X-Portal", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"esquema\":\"\",\"pedido\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("Descreva o que o script deve retornar."));
    }

    @Test
    void linhaDoTempoComLogin() throws Exception {
        mvc.perform(get("/api/reforma/linha-do-tempo").with(user("teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marcos[0].id").value("ec-132"))
                .andExpect(jsonPath("$.quadroPorAno").isArray());
    }

    @Test
    void rotasDaTelaDevolvemOIndex() throws Exception {
        mvc.perform(get("/sql")).andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/linha-do-tempo")).andExpect(forwardedUrl("/index.html"));
    }
}
