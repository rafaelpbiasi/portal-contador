package com.portalcontador.coleta.dou;

import java.time.LocalDate;

/**
 * Um ato do DOU como vem no XML do INLABS ({@code <article>}).
 *
 * @param id        atributo id (identificador do ato)
 * @param tipo      artType (ex.: "Instrução Normativa", "Lei", "Portaria")
 * @param orgao     artCategory (hierarquia, ex.: "Ministério da Fazenda/Secretaria Especial da Receita Federal")
 * @param urlPdf    pdfPage (link para a página do jornal)
 * @param textoHtml conteúdo de {@code <Texto>} (HTML)
 */
public record DouArtigo(
        String id,
        String nome,
        String secao,
        String tipo,
        LocalDate data,
        String orgao,
        String urlPdf,
        String edicao,
        String pagina,
        String identifica,
        String ementa,
        String titulo,
        String subtitulo,
        String textoHtml) {
}
