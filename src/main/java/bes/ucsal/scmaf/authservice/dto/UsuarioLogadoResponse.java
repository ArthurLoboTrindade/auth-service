package bes.ucsal.scmaf.authservice.dto;

import bes.ucsal.scmaf.authservice.domain.Perfil;

import java.util.Set;
import java.util.stream.Collectors;

public record UsuarioLogadoResponse(Long id, String login, String nome, Set<String> perfis) {

    public static UsuarioLogadoResponse de(Long id, String login, String nome, Set<Perfil> perfis) {
        return  new UsuarioLogadoResponse(id, login, nome, perfis.stream().map(Perfil::name).collect(Collectors.toUnmodifiableSet()));
    }
}
