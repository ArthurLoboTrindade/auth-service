package bes.ucsal.scmaf.authservice.service;

import bes.ucsal.scmaf.authservice.config.JwtProperties;
import bes.ucsal.scmaf.authservice.core.exception.CredenciaisRecusadasException;
import bes.ucsal.scmaf.authservice.core.exception.RegraNegocioException;
import bes.ucsal.scmaf.authservice.domain.Perfil;
import bes.ucsal.scmaf.authservice.dto.IntrospeccaoResponse;
import bes.ucsal.scmaf.authservice.dto.TokenRequest;
import bes.ucsal.scmaf.authservice.dto.TokenResponse;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.*;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class TokenServiceTest {

    private static final JwtProperties PROPS =
            new JwtProperties("scmaf-auth-service", Duration.ofMinutes(30), "scmaf-chave-1");

    private RSAKey chave;
    private JwtDecoder decoder;
    private TokenService service;

    @BeforeEach
    void montar() throws Exception {
        chave = novaChave(PROPS.kid());
        decoder = novoDecoder(chave, PROPS);
        service = novoService(chave, PROPS, Clock.systemUTC());
    }

    // ------------------------------------------------------------ fábricas

    private static RSAKey novaChave(String kid) throws Exception {
        KeyPairGenerator gerador = KeyPairGenerator.getInstance("RSA");
        gerador.initialize(2048);
        KeyPair par = gerador.generateKeyPair();
        return new RSAKey.Builder((RSAPublicKey) par.getPublic())
                .privateKey((RSAPrivateKey) par.getPrivate())
                .keyID(kid)
                .keyUse(KeyUse.SIGNATURE)
                .build();
    }

    private static JwtDecoder novoDecoder(RSAKey chave, JwtProperties props) throws Exception {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(chave.toRSAPublicKey()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.emissor()));
        return decoder;
    }

    private static TokenService novoService(RSAKey chave, JwtProperties props, Clock relogio) throws Exception {
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(chave)));
        return new TokenService(encoder, novoDecoder(chave, props), props, relogio, chave);
    }

    private static TokenRequest admin() {
        return new TokenRequest(1L, "admin@scmaf.local", "Administrador", true,
                Set.of(Perfil.ADMINISTRADOR), null, null);
    }

    private static TokenRequest fiscal(boolean usuarioAtivo, boolean fiscalAtivo) {
        return new TokenRequest(7L, "fiscal@ucsal.br", "Fiscal", usuarioAtivo,
                Set.of(Perfil.COLABORADOR), fiscalAtivo, 3L);
    }

    // ------------------------------------------------------------ emissão

    @Nested
    class Emissao {

        @Test
        void claimsECabecalhoSaemCertos() {
            TokenResponse resposta = service.emitir(fiscal(true, true));
            Jwt jwt = decoder.decode(resposta.token());

            assertThat(jwt.getHeaders()).containsEntry("kid", "scmaf-chave-1");
            assertThat(jwt.getHeaders().get("alg")).hasToString("RS256");

            assertThat(jwt.getClaimAsString("iss")).isEqualTo("scmaf-auth-service");
            assertThat(jwt.getSubject()).isEqualTo("7");
            assertThat(jwt.getClaimAsString("login")).isEqualTo("fiscal@ucsal.br");
            assertThat(jwt.getClaimAsString("nome")).isEqualTo("Fiscal");
            assertThat(jwt.getClaimAsStringList("perfis")).containsExactly("COLABORADOR");
            assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()))
                    .isEqualTo(Duration.ofMinutes(30));
        }

        @Test
        void respostaTrazBearerEUsuarioNosCamposCertos() {
            TokenResponse resposta = service.emitir(admin());

            assertThat(resposta.tipo()).isEqualTo("Bearer");
            assertThat(resposta.expiraEm()).isAfter(Instant.now());
            assertThat(resposta.usuario().id()).isEqualTo(1L);
            assertThat(resposta.usuario().login()).isEqualTo("admin@scmaf.local");
            assertThat(resposta.usuario().nome()).isEqualTo("Administrador");
            assertThat(resposta.usuario().perfis()).containsExactly("ADMINISTRADOR");
        }

        @Test
        void ucIdSoApareceNoTokenDoFiscal() {
            Jwt doFiscal = decoder.decode(service.emitir(fiscal(true, true)).token());
            Jwt doAdmin = decoder.decode(service.emitir(admin()).token());

            assertThat(((Number) doFiscal.getClaim("ucId")).longValue()).isEqualTo(3L);
            assertThat(doAdmin.hasClaim("ucId")).isFalse();
        }

        @Test
        void usuarioInativoERecusado() {
            assertThatThrownBy(() -> service.emitir(fiscal(false, true)))
                    .isInstanceOf(CredenciaisRecusadasException.class);
        }

        @Test
        void fiscalInativoERecusado() {
            assertThatThrownBy(() -> service.emitir(fiscal(true, false)))
                    .isInstanceOf(CredenciaisRecusadasException.class);
        }

        @Test
        void dadosInconsistentesSaoRecusados() {
            TokenRequest usuarioComUc = new TokenRequest(2L, "u@ucsal.br", "U", true,
                    Set.of(Perfil.USUARIO), null, 3L);

            assertThatThrownBy(() -> service.emitir(usuarioComUc))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasFieldOrPropertyWithValue("codigo", "UC_SEM_COLABORADOR");
        }
    }

    // ------------------------------------------------------------ introspecção

    @Nested
    class Introspeccao {

        @Test
        void tokenValidoDevolveUsuarioEUcId() {
            String token = service.emitir(fiscal(true, true)).token();

            IntrospeccaoResponse resposta = service.introspectar(token);

            assertThat(resposta.ativo()).isTrue();
            assertThat(resposta.ucId()).isEqualTo(3L);
            assertThat(resposta.usuario().id()).isEqualTo(7L);
            assertThat(resposta.usuario().login()).isEqualTo("fiscal@ucsal.br");
            assertThat(resposta.usuario().nome()).isEqualTo("Fiscal");
            assertThat(resposta.usuario().perfis()).containsExactly("COLABORADOR");
        }

        @Test
        void tokenDeQuemNaoEFiscalVoltaSemUcId() {
            IntrospeccaoResponse resposta = service.introspectar(service.emitir(admin()).token());

            assertThat(resposta.ativo()).isTrue();
            assertThat(resposta.ucId()).isNull();
        }

        @Test
        void tokenExpiradoEInativo() throws Exception {
            Clock duasHorasAtras = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
            String token = novoService(chave, PROPS, duasHorasAtras).emitir(admin()).token();

            assertInativo(service.introspectar(token));
        }

        @Test
        void tokenDeOutroEmissorEInativo() throws Exception {
            JwtProperties outro = new JwtProperties("outro-emissor", PROPS.validade(), PROPS.kid());
            String token = novoService(chave, outro, Clock.systemUTC()).emitir(admin()).token();

            assertInativo(service.introspectar(token));
        }

        @Test
        void tokenAssinadoPorOutraChaveEInativo() throws Exception {
            RSAKey outraChave = novaChave(PROPS.kid());
            String token = novoService(outraChave, PROPS, Clock.systemUTC()).emitir(admin()).token();

            assertInativo(service.introspectar(token));
        }

        @Test
        void tokenAdulteradoEInativo() {
            String token = service.emitir(admin()).token();
            String[] partes = token.split("\\.");
            String assinatura = partes[2];
            char trocado = assinatura.charAt(10) == 'A' ? 'B' : 'A';
            String adulterado = partes[0] + "." + partes[1] + "."
                    + assinatura.substring(0, 10) + trocado + assinatura.substring(11);

            assertInativo(service.introspectar(adulterado));
        }

        @Test
        void textoQualquerEInativo() {
            assertInativo(service.introspectar("isto-nao-e-um-jwt"));
        }

        private void assertInativo(IntrospeccaoResponse resposta) {
            assertThat(resposta.ativo()).isFalse();
            assertThat(resposta.usuario()).isNull();
            assertThat(resposta.ucId()).isNull();
        }
    }
}