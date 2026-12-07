package com.portalcontador.coleta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.portalcontador.coleta.dou.FonteDou;
import com.portalcontador.coleta.feed.Baixador;
import com.portalcontador.documento.DocumentoRepository;
import com.portalcontador.documento.DocumentoRepository.Filtro;
import com.portalcontador.support.DouFixture;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ColetaIntegrationTest {

    /** "Hoje" nos testes: segunda-feira, 07/12/2026, 12h em Brasília. */
    static final Instant AGORA = Instant.parse("2026-12-07T15:00:00Z");
    static final LocalDate SEXTA = LocalDate.of(2026, 12, 4);

    /** DOU falso: só a seção 1 de sexta-feira existe. Registra cada download pedido. */
    static class DouFalso implements FonteDou {
        final List<String> downloads = new ArrayList<>();
        boolean falharLogin;

        @Override
        public boolean configurada() {
            return true;
        }

        @Override
        public Sessao abrir() throws IOException {
            if (falharLogin) {
                throw new IOException("Login no INLABS falhou");
            }
            return (data, secao, leitor) -> {
                downloads.add(data + "-" + secao);
                if (!data.equals(SEXTA) || !secao.equals("DO1")) {
                    return false;
                }
                leitor.ler(new ByteArrayInputStream(DouFixture.zip(Map.of(
                        "a.xml", DouFixture.artigo("1", "Instrução Normativa",
                                "Ministério da Fazenda/Secretaria Especial da Receita Federal do Brasil", "04/12/2026",
                                "INSTRUÇÃO NORMATIVA RFB Nº 2.400", "Regulamenta a Contribuição sobre Bens e Serviços.",
                                "<p>Art. 1º A apuração da CBS na reforma tributária observará...</p>"),
                        "b.xml", DouFixture.artigo("2", "Lei", "Atos do Poder Legislativo", "04/12/2026",
                                "LEI Nº 15.500", "Altera regras do Simples Nacional.", "<p>Art. 1º ...</p>"),
                        "c.xml", DouFixture.artigo("3", "Portaria", "Ministério da Saúde", "04/12/2026",
                                "PORTARIA Nº 9", "Assunto de saúde.", "<p>Texto.</p>")))));
                return true;
            };
        }
    }

    static class BaixadorFalso extends Baixador {
        @Override
        public byte[] baixar(String url) {
            String corpo = url.endsWith("/RSS") ? DouFixture.RSS_GOVBR : DouFixture.PAGINA_NOTICIA;
            return corpo.getBytes(StandardCharsets.UTF_8);
        }
    }

    @TestConfiguration
    static class Fakes {
        @Bean
        @Primary
        DouFalso douFalso() {
            return new DouFalso();
        }

        @Bean
        @Primary
        Baixador baixadorFalso() {
            return new BaixadorFalso();
        }

        @Bean
        @Primary
        Clock relogioFixo() {
            return Clock.fixed(AGORA, ZoneOffset.UTC);
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ColetaService service;
    @Autowired
    DocumentoRepository documentos;
    @Autowired
    DouFalso dou;
    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void limpar() {
        jdbc.sql("TRUNCATE documento, coleta").update();
        dou.downloads.clear();
        dou.falharLogin = false;
    }

    @Test
    void coletaGravaSoOrgaosAcompanhadosENaoRepete() {
        ColetaService.Resumo r = service.executar(null);

        assertThat(r.executada()).isTrue();
        // Fazenda + lei entram; Saúde fica de fora. Mais 1 notícia (a pasta do feed é ignorada).
        assertThat(documentos.contarPorFonte()).containsEntry("DOU", 2L).containsEntry("RFB_NOTICIAS", 1L);
        // 4 dias (04 a 07/12) x 2 seções
        assertThat(dou.downloads).hasSize(8);

        dou.downloads.clear();
        ColetaService.Resumo segunda = service.executar(null);
        assertThat(segunda.linhas()).allSatisfy(l -> assertThat(l.novos()).isZero());
        // Sexta (OK) e sábado/domingo (sem edição, confirmados depois do dia) não são baixados de novo;
        // hoje é conferido outra vez, porque ainda pode sair edição extra.
        assertThat(dou.downloads).containsExactlyInAnyOrder("2026-12-07-DO1", "2026-12-07-DO1E");
    }

    @Test
    void falhaNoLoginNaoImpedeAsNoticias() {
        dou.falharLogin = true;
        ColetaService.Resumo r = service.executar(null);
        assertThat(r.linhas()).anySatisfy(l -> {
            assertThat(l.fonte()).isEqualTo("DOU");
            assertThat(l.status()).isEqualTo("ERRO");
        });
        assertThat(documentos.contarPorFonte()).containsEntry("RFB_NOTICIAS", 1L).doesNotContainKey("DOU");
    }

    @Test
    void buscaIgnoraAcentosEMarcaOTrecho() {
        service.executar(null);

        var r = documentos.buscar(new Filtro("contribuicao bens servicos", null, null, null, null), 0, 20);
        assertThat(r.total()).isEqualTo(1);
        assertThat(r.itens().get(0).titulo()).contains("2.400");

        var reforma = documentos.buscar(new Filtro("reforma tributaria", null, null, null, null), 0, 20);
        assertThat(reforma.itens()).extracting(DocumentoRepository.Resumo::fonte)
                .containsExactlyInAnyOrder("DOU", "RFB_NOTICIAS");

        var frase = documentos.buscar(new Filtro("\"simples nacional\"", null, null, null, null), 0, 20);
        assertThat(frase.itens()).singleElement().satisfies(d -> assertThat(d.tipo()).isEqualTo("Lei"));

        var filtrada = documentos.buscar(new Filtro(null, "DOU", "instrução", SEXTA, SEXTA), 0, 20);
        assertThat(filtrada.total()).isEqualTo(1);

        var nada = documentos.buscar(new Filtro("inexistentepalavra", null, null, null, null), 0, 20);
        assertThat(nada.total()).isZero();
    }

    @Test
    void noticiaGuardaTextoDaPagina() {
        service.executar(null);
        var r = documentos.buscar(new Filtro("segundo paragrafo", "RFB_NOTICIAS", null, null, null), 0, 20);
        assertThat(r.itens()).singleElement().satisfies(d -> {
            var det = documentos.porId(d.id()).orElseThrow();
            assertThat(det.texto()).isEqualTo("Primeiro parágrafo da notícia.\n\nSegundo parágrafo, com CBS.");
            assertThat(det.dataPublicacao()).isEqualTo(LocalDate.of(2026, 12, 6));
        });
    }

    @Test
    void rotaAgendadaExigeToken() throws Exception {
        mvc.perform(post(ColetaController.ROTA_AGENDADA)).andExpect(status().isForbidden());
        mvc.perform(post(ColetaController.ROTA_AGENDADA).header("X-Coleta-Token", "errado"))
                .andExpect(status().isForbidden());
        mvc.perform(post(ColetaController.ROTA_AGENDADA).header("X-Coleta-Token", "token-de-teste"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executada").value(true));
    }

    @Test
    void apisDeDocumentosEStatus() throws Exception {
        service.executar(null);
        mvc.perform(get("/api/documentos").param("q", "tributária").with(user("teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.itens[0].trecho").exists());
        mvc.perform(get("/api/documentos").param("de", "data-ruim").with(user("teste")))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/documentos/999999").with(user("teste")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("Documento não encontrado."));
        mvc.perform(get("/api/coleta/status").with(user("teste")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.douConfigurado").value(true))
                .andExpect(jsonPath("$.totais.DOU").value(2));
        mvc.perform(post("/api/coleta/executar").with(user("teste"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/documentos")).andExpect(status().isUnauthorized());
    }
}
