package com.portalcontador.documento;

import java.time.LocalDate;

/** Documento a gravar (ato do DOU, notícia...). Campos opcionais podem ser nulos. */
public record Documento(
        String fonte,
        String chaveExterna,
        String tipo,
        String orgao,
        String titulo,
        String ementa,
        String texto,
        String url,
        LocalDate dataPublicacao,
        String secao,
        String edicao,
        String pagina) {
}
