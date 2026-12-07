package com.portalcontador.coleta;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import com.portalcontador.util.Textos;

/** Converte o HTML dos atos e notícias em texto simples, preservando parágrafos. */
public final class Html {

    private Html() {
    }

    public static String paraTexto(String html) {
        if (Textos.vazio(html)) {
            return null;
        }
        Document doc = Jsoup.parseBodyFragment(html);
        doc.select("script, style").remove();
        Elements blocos = doc.select("p, li, h1, h2, h3, h4, h5, h6, tr");
        String texto;
        if (blocos.isEmpty()) {
            texto = doc.body().wholeText();
        } else {
            StringBuilder sb = new StringBuilder();
            for (Element b : blocos) {
                // Só blocos "folha", para não repetir o texto de um <li> que contém <p>.
                if (!b.select("p, li, tr").stream().anyMatch(filho -> filho != b)) {
                    String t = b.text();
                    if (!t.isBlank()) {
                        sb.append(t).append("\n\n");
                    }
                }
            }
            texto = sb.toString();
        }
        return Textos.limpar(texto);
    }
}
