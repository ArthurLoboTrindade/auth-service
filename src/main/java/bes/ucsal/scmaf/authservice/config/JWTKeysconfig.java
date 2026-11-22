package bes.ucsal.scmaf.authservice.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.*;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;

@Slf4j
@Configuration
public class JWTKeysconfig {

    private static KeyPair gerarPar() {
        try {
            KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
            keyGen.initialize(2048);
            return keyGen.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("RSA initialization problem", e);
        }
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    RSAKey chaveRSA(JwtProperties props) {
        KeyPair keyPair = gerarPar();
        String kid = props.kid() + "-" + Instant.now().getEpochSecond();
        log.warn("Par RSA gerado em memoria (kid={}); tokens emitidos antes deste restart deixam de valer.", kid);

        return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                         .privateKey((RSAPrivateKey) keyPair.getPrivate())
                         .keyID(kid)
                         .keyUse(KeyUse.SIGNATURE)
                         .build();

    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey chaveRSA) {
        JWKSource<SecurityContext> fonte = new ImmutableJWKSet<>(new JWKSet(chaveRSA));
        return new NimbusJwtEncoder(fonte);
    }

    @Bean
    JwtDecoder jwtDecoder(RSAKey chaveRSA, JwtProperties props) throws Exception {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(chaveRSA.toRSAPublicKey()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.emissor()));
        return decoder;
    }

}
