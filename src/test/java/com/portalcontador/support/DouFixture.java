package com.portalcontador.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Monta XMLs e ZIPs no formato do INLABS para os testes. */
public final class DouFixture {

    private DouFixture() {
    }

    public static String artigo(String id, String tipo, String orgao, String data, String identifica, String ementa,
            String textoHtml) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <xml>
                  <article id="%s" name="%s" idOficio="1" pubName="DO1" artType="%s" pubDate="%s"
                           artClass="00001" artCategory="%s" artSize="12" artNotes=""
                           numberPage="45" pdfPage="http://pesquisa.in.gov.br/imprensa/jsp/visualiza/index.jsp?pagina=45"
                           editionNumber="230" highlightType="" highlightPriority="" highlight="" highlightimage=""
                           highlightimagename="" idMateria="%s">
                    <body>
                      <Identifica><![CDATA[%s]]></Identifica>
                      <Data><![CDATA[]]></Data>
                      <Ementa><![CDATA[%s]]></Ementa>
                      <Titulo />
                      <SubTitulo />
                      <Texto><![CDATA[%s]]></Texto>
                    </body>
                    <Midias />
                  </article>
                </xml>
                """.formatted(id, "Nome " + id, tipo, data, orgao, id, identifica, ementa, textoHtml);
    }

    /** ZIP com os arquivos dados (nome -> conteúdo). */
    public static byte[] zip(Map<String, String> arquivos) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream(); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (var e : arquivos.entrySet()) {
                zip.putNextEntry(new ZipEntry(e.getKey()));
                zip.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            zip.finish();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static final String RSS_GOVBR = """
            <?xml version="1.0" encoding="utf-8" ?>
            <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns:dc="http://purl.org/dc/elements/1.1/"
                     xmlns="http://purl.org/rss/1.0/">
              <channel rdf:about="https://www.gov.br/receitafederal/rss"><title>Notícias</title></channel>
              <item rdf:about="https://www.gov.br/receitafederal/noticia-1">
                <title>Receita publica regras do IBS</title>
                <link>https://www.gov.br/receitafederal/noticia-1</link>
                <description>Nova instrução sobre a reforma tributária.</description>
                <dc:date>2026-12-07T01:30:00Z</dc:date>
                <dc:type>collective.nitf.content</dc:type>
              </item>
              <item rdf:about="https://www.gov.br/receitafederal/pasta">
                <title>2026</title>
                <link>https://www.gov.br/receitafederal/pasta</link>
                <description></description>
                <dc:date>2026-12-01T10:00:00Z</dc:date>
                <dc:type>Folder</dc:type>
              </item>
            </rdf:RDF>
            """;

    public static final String PAGINA_NOTICIA = """
            <html><body><article><p>Notícias</p><h1 class="documentFirstHeading">Receita publica regras do IBS</h1>
            <div id="parent-fieldname-text"><p>Primeiro parágrafo da notícia.</p><p>Segundo parágrafo, com CBS.</p></div>
            </article></body></html>
            """;
}
