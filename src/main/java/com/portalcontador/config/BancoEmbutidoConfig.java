package com.portalcontador.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Postgres de verdade rodando dentro do próprio processo, sem Docker e sem instalar nada. Usado só no
 * desenvolvimento local e nos testes ({@code app.banco.embutido=true}). Em produção o banco é o Neon.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(name = "io.zonky.test.db.postgres.embedded.EmbeddedPostgres")
@ConditionalOnProperty(prefix = "app.banco", name = "embutido", havingValue = "true")
public class BancoEmbutidoConfig {

    private static final Logger log = LoggerFactory.getLogger(BancoEmbutidoConfig.class);

    /**
     * @param diretorio pasta onde os dados ficam guardados entre execuções; vazio = pasta temporária
     *                  apagada no fim (testes)
     */
    @Bean(destroyMethod = "close")
    EmbeddedPostgres postgresEmbutido(@Value("${app.banco.diretorio:}") String diretorio) throws IOException {
        EmbeddedPostgres.Builder builder = EmbeddedPostgres.builder().setPort(0);
        if (!diretorio.isBlank()) {
            Path pasta = Path.of(diretorio).toAbsolutePath();
            Files.createDirectories(pasta);
            encerrarServidorOrfao(pasta);
            builder.setDataDirectory(pasta).setCleanDataDirectory(false);
        }
        EmbeddedPostgres pg = builder.start();
        log.info("Postgres embutido na porta {} ({})", pg.getPort(),
                diretorio.isBlank() ? "temporário" : Path.of(diretorio).toAbsolutePath());
        return pg;
    }

    /**
     * Se a aplicação anterior foi encerrada à força (terminal fechado, processo morto), o Postgres dela pode
     * ter ficado rodando com o arquivo postmaster.pid na pasta, e o novo não sobe. Encerra esse Postgres órfão
     * (só se o processo for mesmo um postgres) ou apaga a trava que sobrou.
     */
    static void encerrarServidorOrfao(Path pasta) throws IOException {
        Path trava = pasta.resolve("postmaster.pid");
        if (!Files.exists(trava)) {
            return;
        }
        long pid;
        try {
            pid = Long.parseLong(Files.readAllLines(trava).get(0).strip());
        } catch (RuntimeException e) {
            Files.deleteIfExists(trava);
            return;
        }
        var processo = ProcessHandle.of(pid);
        boolean ehPostgres = processo.flatMap(p -> p.info().command())
                .map(c -> Path.of(c).getFileName().toString().toLowerCase(java.util.Locale.ROOT).startsWith("postgres"))
                .orElse(false);
        if (processo.isPresent() && processo.get().isAlive() && ehPostgres) {
            log.warn("Encerrando Postgres embutido que ficou rodando de uma execução anterior (pid {}).", pid);
            processo.get().descendants().forEach(ProcessHandle::destroy);
            processo.get().destroy();
            try {
                processo.get().onExit().get(15, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Exception e) {
                processo.get().destroyForcibly();
            }
        }
        Files.deleteIfExists(trava);
    }

    @Bean
    DataSource dataSource(EmbeddedPostgres pg) {
        try {
            return pg.getPostgresDatabase();
        } catch (RuntimeException e) {
            throw new UncheckedIOException(new IOException("Não foi possível abrir o Postgres embutido", e));
        }
    }
}
