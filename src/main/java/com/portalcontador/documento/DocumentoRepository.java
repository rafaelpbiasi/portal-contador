package com.portalcontador.documento;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.portalcontador.util.Textos;

@Repository
public class DocumentoRepository {

    /** Marcadores do trecho em destaque (o frontend troca por realce, sem interpretar HTML). */
    public static final String INICIO_DESTAQUE = "[[[";
    public static final String FIM_DESTAQUE = "]]]";

    private static final int MAX_TEXTO = 200_000;

    public record Filtro(String termo, String fonte, String tipo, LocalDate de, LocalDate ate) {
    }

    public record Resumo(long id, String fonte, String tipo, String orgao, String titulo, String ementa, String url,
            LocalDate dataPublicacao, String trecho) {
    }

    public record Detalhe(long id, String fonte, String tipo, String orgao, String titulo, String ementa,
            String texto, String url, LocalDate dataPublicacao, String secao, String edicao, String pagina) {
    }

    public record Pagina<T>(List<T> itens, long total, int pagina, int tamanho) {
    }

    private final JdbcClient jdbc;

    public DocumentoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Grava se ainda não existir (mesma fonte + chave). Devolve true se gravou. */
    public boolean inserirSeNovo(Documento d) {
        String texto = Textos.cortar(d.texto(), MAX_TEXTO);
        String buscaTexto = Textos.semAcentos(String.join(" ",
                nn(d.tipo()), nn(d.titulo()), nn(d.ementa()), nn(texto)));
        int linhas = jdbc.sql("""
                INSERT INTO documento (fonte, chave_externa, tipo, orgao, titulo, ementa, texto, url,
                                       data_publicacao, secao, edicao, pagina, busca_texto)
                VALUES (:fonte, :chave, :tipo, :orgao, :titulo, :ementa, :texto, :url,
                        :data, :secao, :edicao, :pagina, :busca)
                ON CONFLICT (fonte, chave_externa) DO NOTHING
                """)
                .param("fonte", d.fonte())
                .param("chave", d.chaveExterna())
                .param("tipo", d.tipo())
                .param("orgao", d.orgao())
                .param("titulo", d.titulo())
                .param("ementa", d.ementa())
                .param("texto", texto)
                .param("url", d.url())
                .param("data", d.dataPublicacao())
                .param("secao", d.secao())
                .param("edicao", d.edicao())
                .param("pagina", d.pagina())
                .param("busca", buscaTexto)
                .update();
        return linhas > 0;
    }

    public boolean existe(String fonte, String chaveExterna) {
        return jdbc.sql("SELECT count(*) FROM documento WHERE fonte = :fonte AND chave_externa = :chave")
                .param("fonte", fonte)
                .param("chave", chaveExterna)
                .query(Long.class)
                .single() > 0;
    }

    public Pagina<Resumo> buscar(Filtro f, int pagina, int tamanho) {
        Map<String, Object> params = new LinkedHashMap<>();
        List<String> where = new ArrayList<>();
        boolean comTermo = !Textos.vazio(f.termo());
        if (comTermo) {
            where.add("d.busca @@ websearch_to_tsquery('portuguese', :termo)");
            params.put("termo", Textos.semAcentos(f.termo()));
        }
        if (!Textos.vazio(f.fonte())) {
            where.add("d.fonte = :fonte");
            params.put("fonte", f.fonte());
        }
        if (!Textos.vazio(f.tipo())) {
            where.add("d.tipo ILIKE :tipo");
            params.put("tipo", "%" + f.tipo().strip() + "%");
        }
        if (f.de() != null) {
            where.add("d.data_publicacao >= :de");
            params.put("de", f.de());
        }
        if (f.ate() != null) {
            where.add("d.data_publicacao <= :ate");
            params.put("ate", f.ate());
        }
        String condicao = where.isEmpty() ? "" : "WHERE " + String.join(" AND ", where);

        long total = jdbc.sql("SELECT count(*) FROM documento d " + condicao)
                .params(params)
                .query(Long.class)
                .single();

        String trecho = comTermo
                ? """
                  ts_headline('portuguese', coalesce(d.ementa, '') || ' ' || left(coalesce(d.texto, ''), 20000),
                              websearch_to_tsquery('portuguese', :termo),
                              'StartSel=[[[, StopSel=]]], MaxFragments=2, MaxWords=30, MinWords=12')"""
                : "left(coalesce(d.ementa, d.texto, ''), 300)";
        String ordem = comTermo
                ? "ts_rank(d.busca, websearch_to_tsquery('portuguese', :termo)) DESC, d.data_publicacao DESC, d.id DESC"
                : "d.data_publicacao DESC, d.id DESC";

        params.put("limite", tamanho);
        params.put("offset", (long) pagina * tamanho);
        List<Resumo> itens = jdbc.sql("""
                SELECT d.id, d.fonte, d.tipo, d.orgao, d.titulo, d.ementa, d.url, d.data_publicacao,
                       %s AS trecho
                FROM documento d
                %s
                ORDER BY %s
                LIMIT :limite OFFSET :offset
                """.formatted(trecho, condicao, ordem))
                .params(params)
                .query((rs, n) -> new Resumo(
                        rs.getLong("id"),
                        rs.getString("fonte"),
                        rs.getString("tipo"),
                        rs.getString("orgao"),
                        rs.getString("titulo"),
                        rs.getString("ementa"),
                        rs.getString("url"),
                        rs.getObject("data_publicacao", LocalDate.class),
                        rs.getString("trecho")))
                .list();
        return new Pagina<>(itens, total, pagina, tamanho);
    }

    public Optional<Detalhe> porId(long id) {
        return jdbc.sql("""
                SELECT id, fonte, tipo, orgao, titulo, ementa, texto, url, data_publicacao, secao, edicao, pagina
                FROM documento WHERE id = :id
                """)
                .param("id", id)
                .query((rs, n) -> new Detalhe(
                        rs.getLong("id"),
                        rs.getString("fonte"),
                        rs.getString("tipo"),
                        rs.getString("orgao"),
                        rs.getString("titulo"),
                        rs.getString("ementa"),
                        rs.getString("texto"),
                        rs.getString("url"),
                        rs.getObject("data_publicacao", LocalDate.class),
                        rs.getString("secao"),
                        rs.getString("edicao"),
                        rs.getString("pagina")))
                .optional();
    }

    /** Quantidade de documentos por fonte. */
    public Map<String, Long> contarPorFonte() {
        Map<String, Long> r = new LinkedHashMap<>();
        jdbc.sql("SELECT fonte, count(*) AS n FROM documento GROUP BY fonte ORDER BY fonte")
                .query(rs -> {
                    r.put(rs.getString("fonte"), rs.getLong("n"));
                });
        return r;
    }

    /** Tipos de documento existentes, para o filtro da tela. */
    public List<String> tipos() {
        return jdbc.sql("SELECT DISTINCT tipo FROM documento WHERE tipo IS NOT NULL ORDER BY tipo")
                .query(String.class)
                .list();
    }

    private static String nn(String s) {
        return s == null ? "" : s;
    }
}
