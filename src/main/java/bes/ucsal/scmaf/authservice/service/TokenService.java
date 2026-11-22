package bes.ucsal.scmaf.authservice.service;

import bes.ucsal.scmaf.authservice.config.JwtProperties;
import bes.ucsal.scmaf.authservice.domain.UsuarioAutenticavel;
import bes.ucsal.scmaf.authservice.dto.IntrospeccaoResponse;
import bes.ucsal.scmaf.authservice.dto.TokenRequest;
import bes.ucsal.scmaf.authservice.dto.TokenResponse;
import bes.ucsal.scmaf.authservice.dto.UsuarioLogadoResponse;
import com.nimbusds.jose.jwk.RSAKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class TokenService {
    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final Clock relogio;
    private final JwtDecoder decoder;
    private final String kid;

    public TokenService(JwtEncoder encoder, JwtDecoder decoder, JwtProperties props, Clock relogio, RSAKey chave) {
        this.encoder = encoder;
        this.decoder = decoder;
        this.props = props;
        this.relogio = relogio;
        this.kid = chave.getKeyID();
    }

    public TokenResponse emitir(TokenRequest pedido) {
        UsuarioAutenticavel usuario = pedido.paraDominio();
        usuario.exigirPodeAutenticar();

        Instant agora = relogio.instant();
        Instant expiraEm = agora.plus(props.validade());

        List<String> perfis = usuario.getPerfis().stream()
                .map(perfil -> perfil.name())
                .sorted()
                .toList();

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(props.emissor())
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .claim("login", usuario.getLogin())
                .claim("nome", usuario.getNome())
                .claim("perfis", perfis);
        if (usuario.getUcId() != null) {
            claims.claim("ucId", usuario.getUcId());
        }

        JwsHeader cabecalho = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(props.kid())
                .build();

        String token = encoder.encode(JwtEncoderParameters.from(cabecalho, claims.build()))
                .getTokenValue();

        UsuarioLogadoResponse resposta = new UsuarioLogadoResponse(
                usuario.getId(), usuario.getLogin(), usuario.getNome(), Set.copyOf(perfis));
        return TokenResponse.bearer(token, expiraEm, resposta);
    }

    public IntrospeccaoResponse introspectar(String token) {
        Jwt jwt;
        try {
            jwt = decoder.decode(token);
        } catch (JwtException e) {
            log.debug("Introspeccao recusada: {}", e.getMessage());
            return IntrospeccaoResponse.inativo();
        }

        List<String> perfis = jwt.getClaimAsStringList("perfis");
        UsuarioLogadoResponse usuario = new UsuarioLogadoResponse(
                Long.valueOf(jwt.getSubject()),
                jwt.getClaimAsString("login"),
                jwt.getClaimAsString("nome"),
                perfis == null ? Set.of() : Set.copyOf(perfis));

        return IntrospeccaoResponse.ativo(usuario, lerUcId(jwt));
    }

    private static Long lerUcId(Jwt jwt) {
        Object valor = jwt.getClaim("ucId");
        return valor instanceof Number numero ? numero.longValue() : null;
    }


}
