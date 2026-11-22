package bes.ucsal.scmaf.authservice.dto;

import bes.ucsal.scmaf.authservice.domain.Perfil;
import bes.ucsal.scmaf.authservice.domain.UsuarioAutenticavel;
import jakarta.validation.constraints.*;

import java.util.Set;

public record TokenRequest(
        @NotNull @Positive Long usuarioId,
        @NotBlank @Size(max=120) String login,
        @NotBlank @Size(max=150) String nome,
        @NotNull Boolean ativo,
        @NotEmpty Set<@NotNull Perfil> perfis,
        Boolean fiscalAtivo,
        @Positive Long ucId) {

    public UsuarioAutenticavel paraDominio(){
        return new UsuarioAutenticavel(usuarioId, login.trim(), nome.trim(), perfis, ativo, fiscalAtivo, ucId);
    }
}
