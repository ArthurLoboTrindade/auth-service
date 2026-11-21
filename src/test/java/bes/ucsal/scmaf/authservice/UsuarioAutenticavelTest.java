package bes.ucsal.scmaf.authservice;


import bes.ucsal.scmaf.authservice.core.exception.CredenciaisRecusadasException;
import bes.ucsal.scmaf.authservice.core.exception.RegraNegocioException;
import bes.ucsal.scmaf.authservice.domain.Perfil;
import bes.ucsal.scmaf.authservice.domain.UsuarioAutenticavel;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class UsuarioAutenticavelTest {

    private static UsuarioAutenticavel naoFiscal(Perfil perfil, boolean usuarioAtivo) {
        return new UsuarioAutenticavel(1L, "pessoa@ucsal.br", "Pessoa", Set.of(perfil),
                usuarioAtivo, null, null);
    }

    private static UsuarioAutenticavel fiscal(boolean usuarioAtivo, boolean fiscalAtivo) {
        return new UsuarioAutenticavel(7L, "fiscal@ucsal.br", "Fiscal", Set.of(Perfil.COLABORADOR),
                usuarioAtivo, fiscalAtivo, 3L);
    }

    @Nested
    class QuemPodeAutenticar {

        @Test
        void usuarioAtivoQueNaoEFiscalPodeAutenticar() {
            UsuarioAutenticavel usuario = naoFiscal(Perfil.USUARIO, true);
            assertThatCode(usuario::exigirPodeAutenticar).doesNotThrowAnyException();
        }

        @Test
        void administradorAtivoPodeAutenticar() {
            UsuarioAutenticavel admin = naoFiscal(Perfil.ADMINISTRADOR, true);
            assertThatCode(admin::exigirPodeAutenticar).doesNotThrowAnyException();
        }

        @Test
        void fiscalAtivoPodeAutenticar() {
            UsuarioAutenticavel fiscal = fiscal(true, true);
            assertThatCode(fiscal::exigirPodeAutenticar).doesNotThrowAnyException();
        }

        @Test
        void usuarioInativoNaoPodeAutenticar() {
            UsuarioAutenticavel usuario = naoFiscal(Perfil.USUARIO, false);
            assertThatThrownBy(usuario::exigirPodeAutenticar)
                    .isInstanceOf(CredenciaisRecusadasException.class)
                    .hasMessageContaining("Usuario inativo");
        }

        @Test
        void fiscalInativoNaoPodeAutenticar() {
            UsuarioAutenticavel fiscal = fiscal(true, false);
            assertThatThrownBy(fiscal::exigirPodeAutenticar)
                    .isInstanceOf(CredenciaisRecusadasException.class)
                    .hasMessageContaining("Fiscal inativo");
        }

        @Test
        void fiscalAtivoComUsuarioInativoNaoPodeAutenticar() {
            UsuarioAutenticavel fiscal = fiscal(false, true);
            assertThatThrownBy(fiscal::exigirPodeAutenticar)
                    .isInstanceOf(CredenciaisRecusadasException.class)
                    .hasMessageContaining("Usuario inativo");
        }
    }

    @Nested
    class DadosInconsistentes {

        @Test
        void semPerfilERecusado() {
            assertThatThrownBy(() -> new UsuarioAutenticavel(1L, "u@ucsal.br", "U", Set.of(),
                    true, null, null))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasFieldOrPropertyWithValue("codigo", "SEM_PERFIL");
        }

        @Test
        void perfisNulosSaoRecusados() {
            assertThatThrownBy(() -> new UsuarioAutenticavel(1L, "u@ucsal.br", "U", null,
                    true, null, null))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasFieldOrPropertyWithValue("codigo", "SEM_PERFIL");
        }

        @Test
        void ucParaQuemNaoEColaboradorERecusada() {
            assertThatThrownBy(() -> new UsuarioAutenticavel(1L, "u@ucsal.br", "U", Set.of(Perfil.USUARIO),
                    true, null, 3L))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasFieldOrPropertyWithValue("codigo", "UC_SEM_COLABORADOR");
        }

        @Test
        void fiscalSemUcERecusado() {
            assertThatThrownBy(() -> new UsuarioAutenticavel(7L, "f@ucsal.br", "F", Set.of(Perfil.COLABORADOR),
                    true, true, null))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasFieldOrPropertyWithValue("codigo", "FISCAL_SEM_UC");
        }

        @Test
        void fiscalInativoSemUcTambemERecusadoNoConstrutor() {
            // dado inconsistente vence conta bloqueada: o erro e de quem montou os dados
            assertThatThrownBy(() -> new UsuarioAutenticavel(7L, "f@ucsal.br", "F", Set.of(Perfil.COLABORADOR),
                    true, false, null))
                    .isInstanceOf(RegraNegocioException.class)
                    .hasFieldOrPropertyWithValue("codigo", "FISCAL_SEM_UC");
        }

        @Test
        void colaboradorQueNaoEFiscalPodeNaoTerUc() {
            assertThatCode(() -> new UsuarioAutenticavel(1L, "c@ucsal.br", "C", Set.of(Perfil.COLABORADOR),
                    true, null, null))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    class Objeto {

        @Test
        void identificaQuemEFiscal() {
            assertThat(fiscal(true, true).ehFiscal()).isTrue();
            assertThat(naoFiscal(Perfil.USUARIO, true).ehFiscal()).isFalse();
        }

        @Test
        void alterarOSetOriginalNaoAlteraOObjeto() {
            Set<Perfil> perfis = new HashSet<>(Set.of(Perfil.USUARIO));
            UsuarioAutenticavel usuario = new UsuarioAutenticavel(1L, "u@ucsal.br", "U", perfis,
                    true, null, null);

            perfis.add(Perfil.ADMINISTRADOR);

            assertThat(usuario.getPerfis()).containsExactly(Perfil.USUARIO);
        }

        @Test
        void perfisNaoPodemSerAlteradosPorFora() {
            UsuarioAutenticavel usuario = naoFiscal(Perfil.USUARIO, true);

            assertThatThrownBy(() -> usuario.getPerfis().add(Perfil.ADMINISTRADOR))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}