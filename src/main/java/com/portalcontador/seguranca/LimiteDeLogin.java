package com.portalcontador.seguranca;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Bloqueia por 15 minutos um IP que errou a senha 5 vezes seguidas. Fica em memória: é zerado quando a
 * instância reinicia, o que basta para um portal de usuário único com senha forte.
 */
@Component
public class LimiteDeLogin {

    static final int MAX_FALHAS = 5;
    static final Duration JANELA = Duration.ofMinutes(15);

    private record Tentativas(int falhas, Instant primeira) {
    }

    private final Map<String, Tentativas> porIp = new ConcurrentHashMap<>();
    private final Clock clock;

    public LimiteDeLogin() {
        this(Clock.systemUTC());
    }

    LimiteDeLogin(Clock clock) {
        this.clock = clock;
    }

    public boolean bloqueado(String ip) {
        Tentativas t = porIp.get(ip);
        if (t == null) {
            return false;
        }
        if (expirou(t)) {
            porIp.remove(ip, t);
            return false;
        }
        return t.falhas() >= MAX_FALHAS;
    }

    public void registrarFalha(String ip) {
        Instant agora = clock.instant();
        porIp.compute(ip, (k, t) -> t == null || expirou(t) ? new Tentativas(1, agora)
                : new Tentativas(t.falhas() + 1, t.primeira()));
    }

    public void registrarSucesso(String ip) {
        porIp.remove(ip);
    }

    private boolean expirou(Tentativas t) {
        return t.primeira().plus(JANELA).isBefore(clock.instant());
    }
}
