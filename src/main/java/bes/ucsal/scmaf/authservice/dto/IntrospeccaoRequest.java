package bes.ucsal.scmaf.authservice.dto;

import jakarta.validation.constraints.NotBlank;

public record IntrospeccaoRequest(@NotBlank String token) {

    @Override
    public String toString() {
        return "IntrospeccaoRequest[token=***]";
    }
}
