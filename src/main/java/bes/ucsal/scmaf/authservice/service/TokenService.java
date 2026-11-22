package bes.ucsal.scmaf.authservice.service;

import bes.ucsal.scmaf.authservice.config.JwtProperties;
import bes.ucsal.scmaf.authservice.domain.Perfil;
import bes.ucsal.scmaf.authservice.domain.UsuarioAutenticavel;
import bes.ucsal.scmaf.authservice.dto.TokenRequest;
import bes.ucsal.scmaf.authservice.dto.TokenResponse;
import bes.ucsal.scmaf.authservice.dto.UsuarioLogadoResponse;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Service
public class TokenService {
    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final Clock relogio;

    public TokenService(JwtEncoder encoder, JwtProperties props, Clock relogio) {
        this.encoder = encoder;
        this.props = props;
        this.relogio = relogio;
    }

    public TokenResponse emitir(TokenRequest pedido) {
        UsuarioAutenticavel usuario = pedido.paraDominio();   // regras 1 a 3 (RegraNegocioException)
        usuario.exigirPodeAutenticar();                       // regras 4 e 5 (CredenciaisRecusadasException)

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
                usuario.getId(), usuario.getNome(), usuario.getLogin(), Set.copyOf(perfis));
        return TokenResponse.bearer(token, expiraEm, resposta);
    }


}
