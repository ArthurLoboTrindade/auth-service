package bes.ucsal.scmaf.authservice.core.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Formato unico de erro da API (RNF32).
 *
 * Toda resposta de erro do sistema tem esta forma, qualquer que seja a causa.
 * O Angular consome sempre o mesmo contrato, e o interceptor do front consegue
 * traduzir a falha em mensagem de tela sem precisar conhecer cada caso.
 *
 * Campos nulos sao omitidos do JSON: "codigo" so aparece em violacao de regra
 * de negocio, e "campos" so em falha de validacao.
 *
 * Exemplo de resposta 400:
 * {
 *   "timestamp": "2026-10-03T14:22:05",
 *   "status": 400,
 *   "erro": "Requisicao invalida",
 *   "mensagem": "Um ou mais campos estao invalidos.",
 *   "caminho": "/api/orgaos-gestores",
 *   "campos": [
 *     { "campo": "sigla", "mensagem": "nao pode estar em branco" }
 *   ]
 * }
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErroResponse(
        LocalDateTime timestamp,
        int status,
        String erro,
        String mensagem,
        String caminho,
        String codigo,
        List<CampoInvalido> campos) {

    public record CampoInvalido(String campo, String mensagem) {
    }

    public static ErroResponse de(int status, String erro, String mensagem, String caminho) {
        return new ErroResponse(LocalDateTime.now(), status, erro, mensagem, caminho, null, null);
    }

    public static ErroResponse comCodigo(int status, String erro, String mensagem,
                                         String caminho, String codigo) {
        return new ErroResponse(LocalDateTime.now(), status, erro, mensagem, caminho, codigo, null);
    }

    public static ErroResponse comCampos(int status, String erro, String mensagem,
                                         String caminho, List<CampoInvalido> campos) {
        return new ErroResponse(LocalDateTime.now(), status, erro, mensagem, caminho, null, campos);
    }
}