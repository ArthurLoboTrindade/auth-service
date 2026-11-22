package bes.ucsal.scmaf.authservice.dto;

import java.time.Instant;

public record TokenResponse(String token, String tipo, Instant expiraEm, UsuarioLogadoResponse usuario) {

    public static TokenResponse bearer(String token, Instant expiraEm, UsuarioLogadoResponse usuario) {
        return new TokenResponse(token, "Bearer", expiraEm, usuario);
    }

    @Override
    public String toString() {
        return "TokenResponse[token=***, tipo=" + tipo + ", expiraEm=" + expiraEm + ", usuario=" + usuario + "]";
    }
}
