package bes.ucsal.scmaf.authservice.domain;

import bes.ucsal.scmaf.authservice.core.exception.CredenciaisRecusadasException;
import bes.ucsal.scmaf.authservice.core.exception.RegraNegocioException;

import java.util.Set;

public class UsuarioAutenticavel {

    private final Long id;
    private final String login;
    private final String nome;
    private final Set<Perfil> perfis;
    private final boolean usuarioAtivo;
    private final Boolean fiscalAtivo;
    private final Long ucId;

    public UsuarioAutenticavel(Long id, String login, String nome, Set<Perfil> perfis, boolean usuarioAtivo, Boolean fiscalAtivo, Long ucId) {
        this.id = id;
        this.login = login;
        this.nome = nome;
        this.perfis = perfis == null ? Set.of() : Set.copyOf(perfis);
        this.usuarioAtivo = usuarioAtivo;
        this.fiscalAtivo = fiscalAtivo;
        this.ucId = ucId;
        validarConsistencia();
    }

    private void validarConsistencia() {
        if (perfis.isEmpty()) {
            throw new RegraNegocioException("O usuario precisa ter ao menos um perfil.", "SEM_PERFIL");
        }
        if (ucId != null && !perfis.contains(Perfil.COLABORADOR)) {
            throw new RegraNegocioException("Somente COLABORADOR pode estar vinculado a uma UC (RN17).", "UC_SEM_COLABORADOR");
        }
        if (ehFiscal() && ucId == null) {
            throw new RegraNegocioException("Fiscal sem unidade de conservacao informada.", "FISCAL_SEM_UC");
        }
    }

    public void exigirPodeAutenticar() {
        if (!usuarioAtivo) {
            throw new CredenciaisRecusadasException("Usuario inativo: login=" + login);
        }
        if (ehFiscal() && !fiscalAtivo) {
            throw new CredenciaisRecusadasException("Fiscal inativo: login=" + login);
        }
    }

    public boolean ehFiscal() {
        return fiscalAtivo != null;
    }

    public Long getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getNome() {
        return nome;
    }

    public Set<Perfil> getPerfis() {
        return perfis;
    }

    public Long getUcId() {
        return ucId;
    }
}
