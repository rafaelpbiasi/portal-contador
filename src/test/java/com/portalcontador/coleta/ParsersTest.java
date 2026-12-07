package com.portalcontador.coleta;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.portalcontador.coleta.dou.DouArtigo;
import com.portalcontador.coleta.dou.DouXmlParser;
import com.portalcontador.coleta.feed.FeedParser;
import com.portalcontador.support.DouFixture;

class ParsersTest {

    @Test
    void lerZipDoDouIgnorandoArquivosQueNaoSaoXmlEXmlQuebrado() throws Exception {
        Map<String, String> arquivos = new LinkedHashMap<>();
        arquivos.put("515_20261204_1.xml", DouFixture.artigo("111", "Instrução Normativa",
                "Ministério da Fazenda/Secretaria Especial da Receita Federal do Brasil", "04/12/2026",
                "INSTRUÇÃO NORMATIVA RFB Nº 2.400, DE 3 DE DEZEMBRO DE 2026", "Dispõe sobre a CBS.",
                "<p class=\"identifica\">INSTRUÇÃO NORMATIVA</p><p>Art. 1º Fica instituída&nbsp;a regra.</p>"));
        arquivos.put("imagem.jpg", "não é xml");
        arquivos.put("quebrado.xml", "<xml><article");

        List<DouArtigo> lidos = new ArrayList<>();
        int total = new DouXmlParser().lerZip(new ByteArrayInputStream(DouFixture.zip(arquivos)), lidos::add);

        assertThat(total).isEqualTo(1);
        DouArtigo a = lidos.get(0);
        assertThat(a.id()).isEqualTo("111");
        assertThat(a.tipo()).isEqualTo("Instrução Normativa");
        assertThat(a.data()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(a.orgao()).startsWith("Ministério da Fazenda");
        assertThat(a.identifica()).contains("2.400");
        assertThat(a.ementa()).isEqualTo("Dispõe sobre a CBS.");
        assertThat(a.textoHtml()).contains("Art. 1º");
        assertThat(a.edicao()).isEqualTo("230");
    }

    @Test
    void xmlComDoctypeEhRecusado() throws Exception {
        String xxe = """
                <?xml version="1.0"?><!DOCTYPE x [<!ENTITY e SYSTEM "file:///c:/windows/win.ini">]>
                <xml><article id="1"><body><Texto>&e;</Texto></body></article></xml>""";
        List<DouArtigo> lidos = new ArrayList<>();
        new DouXmlParser().lerZip(new ByteArrayInputStream(DouFixture.zip(Map.of("a.xml", xxe))), lidos::add);
        assertThat(lidos).isEmpty();
    }

    @Test
    void htmlViraTextoComParagrafos() {
        String texto = Html.paraTexto("<p>Art. 1º Primeiro.</p><p>  Art. 2º&nbsp; Segundo. </p><script>x</script>");
        assertThat(texto).isEqualTo("Art. 1º Primeiro.\n\nArt. 2º Segundo.");
    }

    @Test
    void feedDoGovBrIgnoraPastasEConverteDataParaBrasilia() throws Exception {
        var itens = new FeedParser().ler(DouFixture.RSS_GOVBR.getBytes(StandardCharsets.UTF_8));
        assertThat(itens).hasSize(1);
        assertThat(itens.get(0).titulo()).isEqualTo("Receita publica regras do IBS");
        // 01:30 UTC de 07/12 ainda é 06/12 em Brasília.
        assertThat(itens.get(0).data()).isEqualTo(LocalDate.of(2026, 12, 6));
    }

    @Test
    void feedRss2() throws Exception {
        String rss2 = """
                <rss version="2.0"><channel><item><title>T</title><link>https://x/1</link>
                <pubDate>Mon, 07 Dec 2026 15:00:00 GMT</pubDate></item></channel></rss>""";
        var itens = new FeedParser().ler(rss2.getBytes(StandardCharsets.UTF_8));
        assertThat(itens).singleElement().satisfies(i -> assertThat(i.data()).isEqualTo(LocalDate.of(2026, 12, 7)));
    }
}
