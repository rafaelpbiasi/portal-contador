package com.portalcontador.seguranca;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;

/**
 * Cookie "lembrar de mim" que continua válido depois que o servidor reinicia.
 *
 * <p>O padrão do Spring assina o cookie com a senha <em>codificada</em> do usuário. Aqui a senha é codificada
 * com BCrypt na subida, com salt aleatório, então a assinatura mudaria a cada reinício (no Cloud Run, sempre que
 * a instância dorme) e o usuário seria deslogado. Por isso a assinatura usa o SHA-256 da senha configurada:
 * é estável entre reinícios e, se a senha mudar, os cookies antigos deixam de valer.
 */
class LembrarDeMim extends TokenBasedRememberMeServices {

    private final String impressaoDaSenha;

    LembrarDeMim(String chave, UserDetailsService uds, String senha) {
        super(chave, uds, RememberMeTokenAlgorithm.SHA256);
        this.impressaoDaSenha = sha256(senha);
    }

    @Override
    protected String makeTokenSignature(long tokenExpiryTime, String username, String password,
            RememberMeTokenAlgorithm algorithm) {
        return super.makeTokenSignature(tokenExpiryTime, username, impressaoDaSenha, algorithm);
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
