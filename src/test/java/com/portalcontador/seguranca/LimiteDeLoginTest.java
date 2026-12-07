package com.portalcontador.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LimiteDeLoginTest {

    static class RelogioManual extends Clock {
        Instant agora = Instant.parse("2026-12-07T12:00:00Z");

        @Override
        public Instant instant() {
            return agora;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }

    @Test
    void bloqueiaDepoisDoLimiteELiberaDepoisDaJanela() {
        RelogioManual relogio = new RelogioManual();
        LimiteDeLogin limite = new LimiteDeLogin(relogio);
        for (int i = 0; i < LimiteDeLogin.MAX_FALHAS - 1; i++) {
            limite.registrarFalha("1.1.1.1");
        }
        assertThat(limite.bloqueado("1.1.1.1")).isFalse();
        limite.registrarFalha("1.1.1.1");
        assertThat(limite.bloqueado("1.1.1.1")).isTrue();
        assertThat(limite.bloqueado("2.2.2.2")).isFalse();

        relogio.agora = relogio.agora.plus(LimiteDeLogin.JANELA).plusSeconds(1);
        assertThat(limite.bloqueado("1.1.1.1")).isFalse();
    }

    @Test
    void sucessoZeraAsFalhas() {
        LimiteDeLogin limite = new LimiteDeLogin(new RelogioManual());
        for (int i = 0; i < LimiteDeLogin.MAX_FALHAS - 1; i++) {
            limite.registrarFalha("1.1.1.1");
        }
        limite.registrarSucesso("1.1.1.1");
        limite.registrarFalha("1.1.1.1");
        assertThat(limite.bloqueado("1.1.1.1")).isFalse();
    }
}
