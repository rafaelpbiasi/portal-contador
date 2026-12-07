package com.portalcontador.coleta;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ColetaRepository {

    public enum Status { OK, SEM_EDICAO, ERRO }

    public record Execucao(long id, String fonte, String referencia, Instant iniciadaEm, Instant terminadaEm,
            String status, int lidos, int novos, String mensagem) {
    }

    private final JdbcClient jdbc;

    public ColetaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void registrar(String fonte, String referencia, Instant inicio, Instant fim, Status status, int lidos,
            int novos, String mensagem) {
        jdbc.sql("""
                INSERT INTO coleta (fonte, referencia, iniciada_em, terminada_em, status, lidos, novos, mensagem)
                VALUES (:fonte, :ref, :inicio, :fim, :status, :lidos, :novos, :msg)
                """)
                .param("fonte", fonte)
                .param("ref", referencia)
                .param("inicio", OffsetDateTime.ofInstant(inicio, java.time.ZoneOffset.UTC))
                .param("fim", OffsetDateTime.ofInstant(fim, java.time.ZoneOffset.UTC))
                .param("status", status.name())
                .param("lidos", lidos)
                .param("novos", novos)
                .param("msg", mensagem)
                .update();
    }

    /**
     * True se a edição do DOU dessa data e seção já foi lida com sucesso, ou se já se confirmou que ela não
     * existe numa consulta feita depois do dia da edição (no próprio dia, uma edição extra ainda pode sair).
     */
    public boolean douJaColetado(LocalDate data, String secao) {
        return jdbc.sql("""
                SELECT count(*) FROM coleta
                WHERE fonte = 'DOU' AND referencia = :ref
                  AND (status = 'OK'
                       OR (status = 'SEM_EDICAO' AND (iniciada_em AT TIME ZONE 'America/Sao_Paulo')::date > :data))
                """)
                .param("ref", referenciaDou(data, secao))
                .param("data", data)
                .query(Long.class)
                .single() > 0;
    }

    public List<Execucao> ultimas(int quantidade) {
        return jdbc.sql("""
                SELECT id, fonte, referencia, iniciada_em, terminada_em, status, lidos, novos, mensagem
                FROM coleta ORDER BY iniciada_em DESC, id DESC LIMIT :n
                """)
                .param("n", quantidade)
                .query((rs, n) -> new Execucao(
                        rs.getLong("id"),
                        rs.getString("fonte"),
                        rs.getString("referencia"),
                        instante(rs.getObject("iniciada_em", OffsetDateTime.class)),
                        instante(rs.getObject("terminada_em", OffsetDateTime.class)),
                        rs.getString("status"),
                        rs.getInt("lidos"),
                        rs.getInt("novos"),
                        rs.getString("mensagem")))
                .list();
    }

    public static String referenciaDou(LocalDate data, String secao) {
        return data + "-" + secao;
    }

    private static Instant instante(OffsetDateTime t) {
        return t == null ? null : t.toInstant();
    }
}
