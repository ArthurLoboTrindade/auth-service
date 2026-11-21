package bes.ucsal.scmaf.authservice.core.exception;

/**
 * Regra de negocio violada: a requisicao esta bem formada, mas o dominio
 * nao permite a operacao.
 *
 * Exemplos no SCMAF:
 *   - excluir OAG que possui UC vinculada            (RN07)
 *   - aprovar solicitacao com sobreposicao de horario (RN12)
 *   - reprovar sem justificativa                      (RN14)
 *   - inativar fiscal sem informar o motivo           (RN08)
 *
 * Vira HTTP 422 (Unprocessable Entity): o servidor entendeu o pedido e
 * recusou por regra, nao por sintaxe. 400 ficaria ambiguo com erro de
 * formato, e 500 seria mentira — nao houve falha do sistema.
 *
 * O codigo e opcional e serve para o front tratar um caso especifico
 * sem comparar texto de mensagem.
 */
public class RegraNegocioException extends RuntimeException {

    private final String codigo;

    public RegraNegocioException(String mensagem) {
        this(mensagem, null);
    }

    public RegraNegocioException(String mensagem, String codigo) {
        super(mensagem);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}