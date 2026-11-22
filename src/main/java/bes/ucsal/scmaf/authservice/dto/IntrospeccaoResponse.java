package bes.ucsal.scmaf.authservice.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record IntrospeccaoResponse(boolean ativo, UsuarioLogadoResponse usuario, Long ucId) {

    public static IntrospeccaoResponse inativo() {
        return new IntrospeccaoResponse(false, null, null);
    }

    public static IntrospeccaoResponse ativo(UsuarioLogadoResponse usuario, Long ucId) {
        return new IntrospeccaoResponse(true, usuario, ucId);
    }
}
