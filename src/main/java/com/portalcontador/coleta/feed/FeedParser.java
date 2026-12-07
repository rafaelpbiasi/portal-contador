package com.portalcontador.coleta.feed;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Lê feeds RSS 1.0 (RDF, usado pelo gov.br) e RSS 2.0. Ignora itens que o gov.br marca como pasta, coleção,
 * imagem ou link (dc:type diferente de notícia).
 */
public class FeedParser {

    static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    public record Item(String titulo, String link, String descricao, LocalDate data) {
    }

    public List<Item> ler(byte[] xml) throws IOException {
        Document doc;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setExpandEntityReferences(false);
            f.setNamespaceAware(false);
            var builder = f.newDocumentBuilder();
            builder.setErrorHandler(null);
            doc = builder.parse(new ByteArrayInputStream(xml));
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Feed inválido: " + e.getMessage(), e);
        }

        List<Item> itens = new ArrayList<>();
        NodeList nos = doc.getElementsByTagName("item");
        for (int i = 0; i < nos.getLength(); i++) {
            Element item = (Element) nos.item(i);
            String tipo = filho(item, "dc:type");
            if (tipo != null && !tipo.equals("collective.nitf.content") && !tipo.equalsIgnoreCase("News Item")) {
                continue;
            }
            String titulo = filho(item, "title");
            String link = filho(item, "link");
            if (titulo == null || link == null) {
                continue;
            }
            LocalDate data = data(filho(item, "dc:date"), filho(item, "pubDate"));
            itens.add(new Item(titulo, link, filho(item, "description"), data));
        }
        return itens;
    }

    private static String filho(Element pai, String nome) {
        for (Node n = pai.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && e.getNodeName().equals(nome)) {
                String t = e.getTextContent();
                return t == null || t.isBlank() ? null : t.strip();
            }
        }
        return null;
    }

    /** dc:date (ISO 8601, UTC) ou pubDate (RFC 1123), convertidos para a data de Brasília. */
    static LocalDate data(String iso, String rfc) {
        try {
            if (iso != null) {
                return OffsetDateTime.parse(iso).atZoneSameInstant(BRASILIA).toLocalDate();
            }
            if (rfc != null) {
                return ZonedDateTime.parse(rfc, DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.ENGLISH))
                        .withZoneSameInstant(BRASILIA).toLocalDate();
            }
        } catch (DateTimeParseException e) {
            // cai no padrão abaixo
        }
        return null;
    }
}
