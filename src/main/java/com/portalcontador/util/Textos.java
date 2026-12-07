package com.portalcontador.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Textos {

    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");
    private static final Pattern ESPACOS = Pattern.compile("[ \\t\\x0B\\f\\u00A0]+");
    private static final Pattern MUITAS_LINHAS = Pattern.compile("\\n{3,}");

    private Textos() {
    }

    /** "Tributária" -> "tributaria". Usado na gravação e na busca, para a busca ignorar acentos. */
    public static String semAcentos(String s) {
        if (s == null) {
            return "";
        }
        return ACENTOS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    /** Tira espaços repetidos e linhas em branco em excesso. */
    public static String limpar(String s) {
        if (s == null) {
            return null;
        }
        String r = s.replace("\r", "");
        r = ESPACOS.matcher(r).replaceAll(" ");
        r = r.lines().map(String::strip).reduce((a, b) -> a + "\n" + b).orElse("");
        return MUITAS_LINHAS.matcher(r).replaceAll("\n\n").strip();
    }

    /** Corta no tamanho máximo sem quebrar no meio de uma palavra. */
    public static String cortar(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        int corte = s.lastIndexOf(' ', max);
        return s.substring(0, corte > max / 2 ? corte : max).strip() + "…";
    }

    public static boolean vazio(String s) {
        return s == null || s.isBlank();
    }
}
