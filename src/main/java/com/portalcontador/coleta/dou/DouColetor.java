package com.portalcontador.coleta.dou;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import com.portalcontador.coleta.Html;
import com.portalcontador.config.AppProperties;
import com.portalcontador.documento.Documento;
import com.portalcontador.documento.DocumentoRepository;
import com.portalcontador.util.Textos;

/** Lê uma edição do DOU e grava os atos dos órgãos de interesse. */
@Component
public class DouColetor {

    public static final String FONTE = "DOU";

    public record Resultado(boolean edicaoExiste, int lidos, int relevantes, int novos) {
    }

    private final DocumentoRepository documentos;
    private final List<String> orgaos;
    private final DouXmlParser parser = new DouXmlParser();

    public DouColetor(DocumentoRepository documentos, AppProperties properties) {
        this.documentos = documentos;
        this.orgaos = properties.coleta().orgaosDou().stream().map(Textos::semAcentos).toList();
    }

    public Resultado coletar(FonteDou.Sessao sessao, LocalDate data, String secao) throws IOException {
        int[] cont = new int[3]; // lidos, relevantes, novos
        boolean existe = sessao.baixar(data, secao, zip -> parser.lerZip(zip, artigo -> {
            cont[0]++;
            if (relevante(artigo)) {
                cont[1]++;
                if (documentos.inserirSeNovo(paraDocumento(artigo, data, secao))) {
                    cont[2]++;
                }
            }
        }));
        return new Resultado(existe, cont[0], cont[1], cont[2]);
    }

    boolean relevante(DouArtigo a) {
        String orgao = Textos.semAcentos(a.orgao());
        return orgaos.stream().anyMatch(orgao::startsWith);
    }

    static Documento paraDocumento(DouArtigo a, LocalDate dataEdicao, String secao) {
        String texto = Html.paraTexto(a.textoHtml());
        String titulo = titulo(a, texto);
        String chave = !Textos.vazio(a.id()) ? a.id() : dataEdicao + ":" + secao + ":" + a.nome();
        return new Documento(
                FONTE,
                chave,
                a.tipo(),
                a.orgao(),
                Textos.cortar(Textos.limpar(titulo), 1000),
                Textos.limpar(a.ementa()),
                texto,
                a.urlPdf(),
                a.data() != null ? a.data() : dataEdicao,
                a.secao() != null ? a.secao() : secao,
                a.edicao(),
                a.pagina());
    }

    /** Avisos que aparecem no lugar do nome do ato; o nome de verdade vem na linha seguinte do texto. */
    private static final java.util.Set<String> AVISOS = java.util.Set.of("republicacao", "retificacao", "errata",
            "republicacao parcial", "retificacoes");

    /**
     * Título do ato. Normalmente é o campo Identifica ("LEI Nº 15.573, DE 4 DE DEZEMBRO DE 2026"). Em
     * republicações e retificações o Identifica é só o aviso ("REPUBLICAÇÃO"); aí o título junta o aviso com a
     * primeira linha do texto que não seja o próprio aviso.
     */
    static String titulo(DouArtigo a, String texto) {
        String base = primeiro(a.identifica(), a.titulo(), a.nome(), a.tipo(), "Ato sem título");
        String chave = Textos.semAcentos(base).replaceAll("[^a-z ]", "").strip();
        if (!AVISOS.contains(chave) || texto == null) {
            return base;
        }
        return texto.lines()
                .map(String::strip)
                .filter(l -> !l.isEmpty() && !Textos.semAcentos(l).replaceAll("[^a-z ]", "").strip().equals(chave))
                .findFirst()
                .map(l -> base.strip() + ": " + Textos.cortar(l, 300))
                .orElse(base);
    }

    private static String primeiro(String... valores) {
        for (String v : valores) {
            if (!Textos.vazio(v)) {
                return v;
            }
        }
        return null;
    }
}
