package com.portalcontador.coleta.feed;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.portalcontador.coleta.Html;
import com.portalcontador.config.AppProperties;
import com.portalcontador.documento.Documento;
import com.portalcontador.documento.DocumentoRepository;
import com.portalcontador.util.Textos;

/** Coleta as notícias de um feed RSS. Para cada notícia nova, baixa a página para guardar o texto completo. */
@Component
public class FeedColetor {

    private static final Logger log = LoggerFactory.getLogger(FeedColetor.class);
    private static final java.util.List<String> SELETORES_CORPO =
            java.util.List.of("#parent-fieldname-text", "[property=rnews:articleBody]", "article");

    public record Resultado(int lidos, int novos) {
    }

    private final Baixador baixador;
    private final DocumentoRepository documentos;
    private final Clock clock;
    private final FeedParser parser = new FeedParser();

    public FeedColetor(Baixador baixador, DocumentoRepository documentos, Clock clock) {
        this.baixador = baixador;
        this.documentos = documentos;
        this.clock = clock;
    }

    public Resultado coletar(AppProperties.Feed feed) throws IOException {
        var itens = parser.ler(baixador.baixar(feed.url()));
        int novos = 0;
        for (FeedParser.Item item : itens) {
            if (documentos.existe(feed.fonte(), item.link())) {
                continue;
            }
            String texto = textoDaPagina(item.link());
            LocalDate data = item.data() != null ? item.data() : LocalDate.now(clock.withZone(FeedParser.BRASILIA));
            Documento d = new Documento(feed.fonte(), item.link(), "Notícia", feed.nome(),
                    Textos.cortar(Textos.limpar(item.titulo()), 1000), Textos.limpar(item.descricao()), texto,
                    item.link(), data, null, null, null);
            if (documentos.inserirSeNovo(d)) {
                novos++;
            }
        }
        return new Resultado(itens.size(), novos);
    }

    /** Corpo da notícia nas páginas do gov.br (#parent-fieldname-text). Falha não impede gravar a notícia. */
    private String textoDaPagina(String url) {
        try {
            var doc = Jsoup.parse(new String(baixador.baixar(url), StandardCharsets.UTF_8), url);
            // Do mais específico ao mais genérico ("article" também traz o cabeçalho da página).
            for (String seletor : SELETORES_CORPO) {
                Element corpo = doc.selectFirst(seletor);
                if (corpo != null) {
                    return Html.paraTexto(corpo.html());
                }
            }
            return null;
        } catch (IOException | RuntimeException e) {
            log.info("Sem texto completo para {}: {}", url, e.getMessage());
            return null;
        }
    }
}
