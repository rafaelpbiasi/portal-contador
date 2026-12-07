package com.portalcontador.coleta.dou;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;

import org.springframework.stereotype.Component;

import com.portalcontador.config.AppProperties;

/**
 * Cliente do INLABS (https://inlabs.in.gov.br), o serviço de dados abertos da Imprensa Nacional que entrega o
 * DOU de cada dia em XML. Exige cadastro gratuito: o login devolve o cookie {@code inlabs_session_cookie}, e
 * cada edição é baixada como {@code index.php?p=AAAA-MM-DD&dl=AAAA-MM-DD-DO1.zip}.
 */
@Component
public class InlabsCliente implements FonteDou {

    static final String COOKIE_SESSAO = "inlabs_session_cookie";
    private static final String USER_AGENT = "portal-contador/1.0 (+coleta diaria do DOU)";

    private final AppProperties.Inlabs config;

    public InlabsCliente(AppProperties properties) {
        this.config = properties.coleta().inlabs();
    }

    @Override
    public boolean configurada() {
        return config.configurado();
    }

    @Override
    public Sessao abrir() throws IOException {
        if (!configurada()) {
            throw new IOException("INLABS não configurado: defina INLABS_EMAIL e INLABS_SENHA.");
        }
        CookieManager cookies = new CookieManager();
        HttpClient http = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .build();

        String form = "email=" + URLEncoder.encode(config.email(), StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(config.senha(), StandardCharsets.UTF_8);
        HttpRequest login = HttpRequest.newBuilder(URI.create(config.url() + "/logar.php"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("User-Agent", USER_AGENT)
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        try {
            http.send(login, HttpResponse.BodyHandlers.discarding());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Login no INLABS interrompido", e);
        }
        boolean logado = cookies.getCookieStore().getCookies().stream()
                .map(HttpCookie::getName)
                .anyMatch(COOKIE_SESSAO::equals);
        if (!logado) {
            throw new IOException("Login no INLABS falhou: confira INLABS_EMAIL e INLABS_SENHA.");
        }
        return (data, secao, leitor) -> baixar(http, data, secao, leitor);
    }

    private boolean baixar(HttpClient http, LocalDate data, String secao, LeitorZip leitor) throws IOException {
        String arquivo = data + "-" + secao + ".zip";
        URI uri = URI.create(config.url() + "/index.php?p=" + data + "&dl=" + arquivo);
        HttpRequest req = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMinutes(5))
                .header("User-Agent", USER_AGENT)
                // Cabeçalho usado pelo script oficial de exemplo da Imprensa Nacional.
                .header("origem", "736372697074")
                .GET()
                .build();
        HttpResponse<InputStream> resp;
        try {
            resp = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Download do DOU interrompido", e);
        }
        try (BufferedInputStream corpo = new BufferedInputStream(resp.body())) {
            if (resp.statusCode() == 404) {
                return false;
            }
            if (resp.statusCode() != 200) {
                throw new IOException("INLABS respondeu " + resp.statusCode() + " para " + arquivo);
            }
            corpo.mark(4096);
            byte[] inicio = corpo.readNBytes(4096);
            corpo.reset();
            if (ehZip(inicio)) {
                leitor.ler(corpo);
                return true;
            }
            String html = new String(inicio, StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT);
            if (html.contains("logar.php")) {
                throw new IOException("A sessão do INLABS expirou durante a coleta.");
            }
            // Página sem o arquivo: não houve essa edição.
            return false;
        }
    }

    static boolean ehZip(byte[] b) {
        return b.length >= 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4;
    }
}
