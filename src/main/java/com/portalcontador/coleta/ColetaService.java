package com.portalcontador.coleta;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.portalcontador.coleta.ColetaRepository.Status;
import com.portalcontador.coleta.dou.DouColetor;
import com.portalcontador.coleta.dou.FonteDou;
import com.portalcontador.coleta.feed.FeedColetor;
import com.portalcontador.config.AppProperties;

/**
 * Executa a coleta: feeds de notícias e as edições do DOU dos últimos dias que ainda não foram lidas. Pode ser
 * chamada várias vezes por dia sem duplicar nada (documentos e edições já coletados são pulados).
 */
@Service
public class ColetaService {

    private static final Logger log = LoggerFactory.getLogger(ColetaService.class);
    static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    /** Limite da coleta retroativa pedida na tela (o INLABS guarda só as edições recentes). */
    static final int MAX_DIAS_RETROATIVOS = 31;

    public record Linha(String fonte, String referencia, String status, int lidos, int novos, String mensagem) {
    }

    public record Resumo(boolean executada, String mensagem, List<Linha> linhas) {
    }

    private final ColetaRepository coletas;
    private final DouColetor douColetor;
    private final FonteDou fonteDou;
    private final FeedColetor feedColetor;
    private final AppProperties.Coleta config;
    private final Clock clock;
    private final ReentrantLock emAndamento = new ReentrantLock();

    public ColetaService(ColetaRepository coletas, DouColetor douColetor, FonteDou fonteDou, FeedColetor feedColetor,
            AppProperties properties, Clock clock) {
        this.coletas = coletas;
        this.douColetor = douColetor;
        this.fonteDou = fonteDou;
        this.feedColetor = feedColetor;
        this.config = properties.coleta();
        this.clock = clock;
    }

    /**
     * @param desde primeira data do DOU a conferir; null = os últimos {@code diasRetroativos} dias
     */
    public Resumo executar(LocalDate desde) {
        if (!emAndamento.tryLock()) {
            return new Resumo(false, "Já existe uma coleta em andamento.", List.of());
        }
        try {
            List<Linha> linhas = new ArrayList<>();
            coletarFeeds(linhas);
            coletarDou(desde, linhas);
            int novos = linhas.stream().mapToInt(Linha::novos).sum();
            long erros = linhas.stream().filter(l -> Status.ERRO.name().equals(l.status())).count();
            String msg = novos + (novos == 1 ? " documento novo" : " documentos novos")
                    + (erros > 0 ? ", " + erros + (erros == 1 ? " falha" : " falhas") : "") + ".";
            log.info("Coleta concluída: {}", msg);
            return new Resumo(true, msg, linhas);
        } finally {
            emAndamento.unlock();
        }
    }

    private void coletarFeeds(List<Linha> linhas) {
        for (AppProperties.Feed feed : config.feeds()) {
            Instant inicio = clock.instant();
            try {
                FeedColetor.Resultado r = feedColetor.coletar(feed);
                registrar(linhas, feed.fonte(), feed.url(), inicio, Status.OK, r.lidos(), r.novos(), null);
            } catch (IOException | RuntimeException e) {
                log.warn("Falha no feed {}: {}", feed.url(), e.getMessage());
                registrar(linhas, feed.fonte(), feed.url(), inicio, Status.ERRO, 0, 0, e.getMessage());
            }
        }
    }

    private void coletarDou(LocalDate desde, List<Linha> linhas) {
        if (!fonteDou.configurada()) {
            linhas.add(new Linha(DouColetor.FONTE, "-", "DESLIGADO", 0, 0,
                    "Configure INLABS_EMAIL e INLABS_SENHA para coletar o DOU."));
            return;
        }
        LocalDate hoje = LocalDate.now(clock.withZone(BRASILIA));
        LocalDate inicio = desde != null ? desde : hoje.minusDays(Math.max(0, config.diasRetroativos()));
        if (inicio.isBefore(hoje.minusDays(MAX_DIAS_RETROATIVOS))) {
            inicio = hoje.minusDays(MAX_DIAS_RETROATIVOS);
        }

        FonteDou.Sessao sessao;
        Instant inicioLogin = clock.instant();
        try {
            sessao = fonteDou.abrir();
        } catch (IOException | RuntimeException e) {
            registrar(linhas, DouColetor.FONTE, "login", inicioLogin, Status.ERRO, 0, 0, e.getMessage());
            return;
        }

        for (LocalDate dia = inicio; !dia.isAfter(hoje); dia = dia.plusDays(1)) {
            for (String secao : config.inlabs().secoes()) {
                if (coletas.douJaColetado(dia, secao)) {
                    continue;
                }
                String ref = ColetaRepository.referenciaDou(dia, secao);
                Instant ini = clock.instant();
                try {
                    DouColetor.Resultado r = douColetor.coletar(sessao, dia, secao);
                    registrar(linhas, DouColetor.FONTE, ref, ini, r.edicaoExiste() ? Status.OK : Status.SEM_EDICAO,
                            r.lidos(), r.novos(),
                            r.edicaoExiste() ? r.relevantes() + " atos dos órgãos acompanhados" : "Sem edição");
                } catch (IOException | RuntimeException e) {
                    log.warn("Falha no DOU {}: {}", ref, e.getMessage());
                    registrar(linhas, DouColetor.FONTE, ref, ini, Status.ERRO, 0, 0, e.getMessage());
                }
            }
        }
    }

    private void registrar(List<Linha> linhas, String fonte, String ref, Instant inicio, Status status, int lidos,
            int novos, String msg) {
        coletas.registrar(fonte, ref, inicio, clock.instant(), status, lidos, novos, msg);
        linhas.add(new Linha(fonte, ref, status.name(), lidos, novos, msg));
    }
}
