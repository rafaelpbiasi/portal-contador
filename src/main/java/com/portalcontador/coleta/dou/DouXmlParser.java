package com.portalcontador.coleta.dou;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Lê o ZIP diário do INLABS: um arquivo XML por ato, cada um com um {@code <article>} cujos atributos trazem
 * os metadados (artType, artCategory, pubDate...) e o {@code <body>} traz Identifica, Ementa, Titulo, SubTitulo
 * e Texto (HTML). Nomes de elementos e atributos são lidos sem diferenciar maiúsculas.
 */
public class DouXmlParser {

    private static final Logger log = LoggerFactory.getLogger(DouXmlParser.class);
    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Um XML de ato não passa disso; protege a memória contra um arquivo estranho dentro do ZIP. */
    private static final int MAX_BYTES_XML = 20 * 1024 * 1024;

    /** Percorre o ZIP entregando cada ato encontrado. XML inválido é registrado e ignorado. */
    public int lerZip(InputStream zip, Consumer<DouArtigo> consumidor) throws IOException {
        int total = 0;
        try (ZipInputStream in = new ZipInputStream(zip)) {
            ZipEntry entrada;
            while ((entrada = in.getNextEntry()) != null) {
                if (entrada.isDirectory() || !entrada.getName().toLowerCase(Locale.ROOT).endsWith(".xml")) {
                    continue;
                }
                byte[] bytes = in.readNBytes(MAX_BYTES_XML);
                try {
                    for (DouArtigo a : lerXml(new ByteArrayInputStream(bytes))) {
                        consumidor.accept(a);
                        total++;
                    }
                } catch (SAXException | IOException | RuntimeException e) {
                    log.warn("XML do DOU ignorado ({}): {}", entrada.getName(), e.getMessage());
                }
            }
        }
        return total;
    }

    public List<DouArtigo> lerXml(InputStream xml) throws SAXException, IOException {
        Document doc = novoBuilder().parse(xml);
        List<DouArtigo> artigos = new ArrayList<>();
        for (Element article : elementos(doc.getDocumentElement(), "article")) {
            artigos.add(artigo(article));
        }
        return artigos;
    }

    private static DouArtigo artigo(Element a) {
        return new DouArtigo(
                atributo(a, "id"),
                atributo(a, "name"),
                atributo(a, "pubName"),
                atributo(a, "artType"),
                data(atributo(a, "pubDate")),
                atributo(a, "artCategory"),
                atributo(a, "pdfPage"),
                atributo(a, "editionNumber"),
                atributo(a, "numberPage"),
                texto(a, "Identifica"),
                texto(a, "Ementa"),
                texto(a, "Titulo"),
                texto(a, "SubTitulo"),
                texto(a, "Texto"));
    }

    private static LocalDate data(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(s.strip(), DATA_BR);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String atributo(Element e, String nome) {
        var attrs = e.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Node n = attrs.item(i);
            if (n.getNodeName().equalsIgnoreCase(nome)) {
                String v = n.getNodeValue();
                return v == null || v.isBlank() ? null : v.strip();
            }
        }
        return null;
    }

    /** Conteúdo do primeiro elemento descendente com o nome dado (texto + CDATA), ou null. */
    private static String texto(Element raiz, String nome) {
        List<Element> achados = elementos(raiz, nome);
        if (achados.isEmpty()) {
            return null;
        }
        String v = achados.get(0).getTextContent();
        return v == null || v.isBlank() ? null : v.strip();
    }

    private static List<Element> elementos(Element raiz, String nome) {
        List<Element> r = new ArrayList<>();
        if (raiz.getNodeName().equalsIgnoreCase(nome)) {
            r.add(raiz);
        }
        NodeList todos = raiz.getElementsByTagName("*");
        for (int i = 0; i < todos.getLength(); i++) {
            Element e = (Element) todos.item(i);
            if (e.getNodeName().equalsIgnoreCase(nome)) {
                r.add(e);
            }
        }
        return r;
    }

    /** Parser sem DTD nem entidades externas (proteção contra XXE). */
    private static DocumentBuilder novoBuilder() {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            f.setNamespaceAware(false);
            DocumentBuilder b = f.newDocumentBuilder();
            b.setErrorHandler(null);
            return b;
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }
}
