# auth-service

Emite e confere o **JWT** do SCMAF. Substitui a sessão (`JSESSIONID`) do monólito.

Só a **Gateway** chama este serviço. Ele não recebe senha: a Gateway confere login e senha
no usuario-service, consulta o fiscal-service e envia aqui os dados já conferidos.

## Como rodar

```bash
./mvnw spring-boot:run
```

ou

```bash
docker build -t scmaf-auth-service .
docker run -p 8081:8081 scmaf-auth-service
```

| Variável | Padrão | Uso |
|---|---|---|
| `SERVER_PORT` | `8081` | Porta |
| `EUREKA_ENABLED` | `true` | `false` para rodar sem o Eureka |
| `EUREKA_URL` | `http://localhost:8761/eureka` | Endereço do Eureka |

Teste rápido: `GET http://localhost:8081/actuator/health` → `{"status":"UP"}`.
Documentação `interativa: http://localhost:8081/swagger-ui.html`

## Emitir um token

`POST /auth/tokens`

```json
{
  "usuarioId": 7,
  "login": "fiscal@ucsal.br",
  "nome": "Fiscal Teste",
  "ativo": true,
  "perfis": ["COLABORADOR"],
  "fiscalAtivo": true,
  "ucId": 3
}
```

`fiscalAtivo` e `ucId` só para fiscal. Para os demais, omita os dois.

Resposta **201**:

```json
{
  "token": "eyJraWQiOi...",
  "tipo": "Bearer",
  "expiraEm": "2026-11-20T18:30:00Z",
  "usuario": { "id": 7, "login": "fiscal@ucsal.br", "nome": "Fiscal Teste", "perfis": ["COLABORADOR"] }
}
```

O objeto `usuario` tem os campos do `UsuarioLogadoResponse` do monólito: a Gateway pode repassá-lo ao front.

| Resposta | Quando |
|---|---|
| 400 | Campo obrigatório faltando, perfil inexistente ou JSON malformado |
| 401 `"Login ou senha invalidos."` | Usuário inativo, ou fiscal inativo |
| 422 `SEM_PERFIL` | Nenhum perfil |
| 422 `UC_SEM_COLABORADOR` | `ucId` para quem não é COLABORADOR (RN17) |
| 422 `FISCAL_SEM_UC` | Fiscal sem `ucId` |

Os erros seguem o `ErroResponse` do monólito.

## Conferir um token

`POST /auth/tokens/introspeccao` com `{ "token": "eyJraWQiOi..." }`

Responde sempre **200**:

```json
{ "ativo": true, "usuario": { "id": 7, "login": "...", "nome": "...", "perfis": ["COLABORADOR"] }, "ucId": 3 }
```

Token inválido, expirado ou adulterado: `{ "ativo": false }`.

## O token

RS256, válido por **30 minutos**. Chave pública em `GET /.well-known/jwks.json`.

| Claim | Conteúdo |
|---|---|
| `iss` | `scmaf-auth-service` |
| `sub` | Id do usuário, como texto |
| `login`, `nome` | Dados do usuário |
| `perfis` | Lista sem o prefixo `ROLE_`, ex.: `["COLABORADOR"]` |
| `ucId` | UC do fiscal; **ausente** para quem não é fiscal |

O par de chaves é gerado a cada inicialização: **se o auth-service reiniciar, todos precisam logar de novo.**
O `kid` também muda a cada subida, então nunca fixe o `kid` no código.

## Validar o token em outro serviço

Dependência `spring-boot-starter-security-oauth2-resource-server` e:

```java
@Bean
JwtDecoder jwtDecoder() {
    NimbusJwtDecoder decoder = NimbusJwtDecoder
            .withJwkSetUri("http://localhost:8081/.well-known/jwks.json").build();
    decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("scmaf-auth-service"));
    return decoder;
}

/** "perfis" vira ROLE_*, então hasRole("ADMINISTRADOR") funciona como no monólito. */
@Bean
JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtGrantedAuthoritiesConverter perfis = new JwtGrantedAuthoritiesConverter();
    perfis.setAuthoritiesClaimName("perfis");
    perfis.setAuthorityPrefix("ROLE_");
    JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
    conversor.setJwtGrantedAuthoritiesConverter(perfis);
    return conversor;
}
```

No `SecurityFilterChain`: `.oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))`.

O que muda em relação ao monólito:

| Monólito | Microserviço |
|---|---|
| `@AuthenticationPrincipal UsuarioAutenticado usuario` | `@AuthenticationPrincipal Jwt jwt` |
| `usuarioLogado.id()` | `Long.valueOf(jwt.getSubject())` |
| `fiscais.findByUsuarioId(id)` para achar a UC (RN17) | claim `ucId` |

Leia o `ucId` sem cast direto, porque ele pode vir como `Integer` ou `Long`:

```java
Long ucId = jwt.getClaim("ucId") instanceof Number n ? n.longValue() : null;   // null = não é fiscal
```
