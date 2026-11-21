# auth-service

Microsserviço de autenticação do **SCMAF** (Sistema de Controle e Monitoramento de Áreas Florestais).
Emite e confere o **JWT** usado por todo o sistema.

Responsável: Arthur · Java 21 · Spring Boot 4.1.3 · Spring Cloud 2025.1.3 · porta **8081**

## Papel na arquitetura

O auth-service **não é chamado pelo front**. Só a API Gateway (que também é o orquestrador)
fala com ele, pela rede interna. As rotas públicas `/api/auth/login`, `/logout`, `/me` e
`/csrf` ficam na Gateway.

No login, a Gateway conduz o fluxo:

```
front ──POST /api/auth/login──▶ Gateway (orquestrador)
                                  1. usuario-service  → confere login e senha
                                  2. fiscal-service   → é fiscal? está ativo? qual UC?
                                  3. auth-service     → POST /auth/tokens  → JWT
                                  4. auditoria-service → registra LOGIN ou LOGIN_FALHA
front ◀── cookie httpOnly com o JWT + { id, nome, login, perfis }
```

O auth-service **nunca recebe senha nem hash**. Ele recebe os dados já conferidos
e decide se a conta pode receber um token.

## Regras de negócio

No monólito, essas regras ficavam em `CredencialJpaRepository`.

| Regra | Resposta |
|---|---|
| Usuário inativo não recebe token | 401 |
| Fiscal inativo não recebe token, mesmo com o usuário ativo | 401 |
| Só COLABORADOR pode estar vinculado a uma UC (RN17) | 422 |
| Fiscal sempre tem UC | 422 |
| O usuário precisa ter ao menos um perfil | 422 |

O 401 usa a mesma mensagem de senha errada do monólito (`"Login ou senha invalidos."`),
para não revelar que a conta existe. O motivo real vai só para o log do serviço.

## Endpoints

| Método e caminho | Quem chama | Para quê |
|---|---|---|
| `POST /auth/tokens` | Gateway, no login | Emite o JWT |
| `POST /auth/tokens/introspeccao` | Gateway, testes | Diz se um token é válido e de quem é |
| `GET /.well-known/jwks.json` | Gateway | Publica a chave pública para validar a assinatura |
| `GET /actuator/health` | Eureka, Docker | Saúde do serviço |

Qualquer outro caminho ou método responde **403**.

### `POST /auth/tokens`

Requisição (fiscal):

```json
{
  "usuarioId": 7,
  "login": "fiscal@ucsal.br",
  "nome": "Fiscal Teste",
  "perfis": ["COLABORADOR"],
  "usuarioAtivo": true,
  "fiscalAtivo": true,
  "ucId": 3
}
```

| Campo | Obrigatório | Observação |
|---|---|---|
| `usuarioId` | sim | Positivo |
| `login` | sim | Até 120 caracteres |
| `nome` | sim | Até 150 caracteres |
| `perfis` | sim | Pelo menos um: `ADMINISTRADOR`, `COLABORADOR`, `USUARIO` |
| `usuarioAtivo` | sim | Status do usuário no usuario-service |
| `fiscalAtivo` | não | Só para fiscal; `null` ou ausente = não é fiscal |
| `ucId` | não | Só para fiscal |

Resposta **201**:

```json
{
  "token": "eyJraWQiOiJzY21hZi1hdXRoLTEiLCJhbGciOiJSUzI1NiJ9...",
  "tipo": "Bearer",
  "expiraEm": "2026-11-20T18:30:00Z",
  "usuario": {
    "id": 7,
    "nome": "Fiscal Teste",
    "login": "fiscal@ucsal.br",
    "perfis": ["COLABORADOR"]
  }
}
```

O objeto `usuario` tem o mesmo formato do `UsuarioLogadoResponse` do monólito.
A Gateway repassa esse objeto ao front, então o contrato com o front não muda.

### `POST /auth/tokens/introspeccao`

Requisição:

```json
{ "token": "eyJraWQiOi..." }
```

Resposta **200**, sempre:

```json
{
  "ativo": true,
  "usuario": { "id": 7, "nome": "Fiscal Teste", "login": "fiscal@ucsal.br", "perfis": ["COLABORADOR"] },
  "ucId": 3,
  "expiraEm": "2026-11-20T18:30:00Z"
}
```

Token inválido, expirado, adulterado ou de outro emissor responde `{ "ativo": false }`,
sem dizer o motivo.

### `GET /.well-known/jwks.json`

Resposta **200**, só com a chave **pública**:

```json
{
  "keys": [
    { "kty": "RSA", "use": "sig", "kid": "scmaf-auth-1", "n": "xGOr-H7A...", "e": "AQAB" }
  ]
}
```

Os campos `d`, `p`, `q`, `dp`, `dq` e `qi` (partes da chave privada) nunca aparecem aqui.

## Erros

Todas as respostas de erro seguem o `ErroResponse` do monólito (RNF32):

```json
{
  "timestamp": "2026-11-20T15:40:12",
  "status": 401,
  "erro": "Nao autenticado",
  "mensagem": "Login ou senha invalidos.",
  "caminho": "/auth/tokens"
}
```

| Status | Quando |
|---|---|
| 400 | Campo obrigatório faltando, perfil inexistente ou JSON malformado |
| 401 | Usuário ou fiscal inativo |
| 403 | Caminho ou método não liberado |
| 404 | Caminho inexistente |
| 422 | Dados inconsistentes: UC sem COLABORADOR, fiscal sem UC, sem perfil |
| 500 | Erro inesperado |

## O token (contrato com a Gateway)

Assinatura **RS256**, cabeçalho com `kid: scmaf-auth-1`, validade de **30 minutos**.

| Claim | Conteúdo |
|---|---|
| `iss` | `scmaf-auth` |
| `sub` | Id do usuário, como texto |
| `login` | Login (e-mail) |
| `nome` | Nome de exibição |
| `perfis` | Lista de perfis |
| `ucId` | UC do fiscal; ausente para quem não é fiscal (usada na RN17) |
| `iat`, `exp` | Emissão e expiração |

A Gateway valida o token com a chave pública do JWKS e confere o emissor `scmaf-auth`.

## Estrutura

```
src/main/java/bes/ucsal/scmaf/authservice/
├── AuthServiceApplication.java
├── config/      SecurityConfig, ChavesJwtConfig (par RSA, JwtEncoder, JwtDecoder)
├── core/        ErroResponse, RegraNegocioException, CredenciaisRecusadasException, ApiExceptionHandler
├── domain/      Perfil e as regras de quem pode receber token
├── dto/         requisições e respostas
├── service/     TokenService (emitir e introspectar)
└── web/         TokenController, JwksController
```

## Como rodar

```bash
./mvnw spring-boot:run
```

Enquanto o discovery-service não existir, rode com `EUREKA_ENABLED=false` para não
encher o log de erros de conexão.

| Variável | Padrão | Uso |
|---|---|---|
| `SERVER_PORT` | `8081` | Porta do serviço |
| `EUREKA_ENABLED` | `true` | `false` para rodar sem o Eureka |
| `EUREKA_URL` | `http://localhost:8761/eureka` | Endereço do Eureka Server |
| `SCMAF_JWT_CHAVEPRIVADA` | — | Arquivo da chave privada (`file:./chaves/jwt-privada.pem`) |
| `SCMAF_JWT_CHAVEPUBLICA` | — | Arquivo da chave pública (`file:./chaves/jwt-publica.pem`) |

Verificação rápida: `GET http://localhost:8081/actuator/health` → `{"status":"UP"}`.

## Chaves

Sem as variáveis de chave, o serviço gera um par RSA novo a cada inicialização.
Isso serve para desenvolver, mas os tokens deixam de valer quando o serviço reinicia.

Para fixar as chaves:

```bash
mkdir -p chaves
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out chaves/jwt-privada.pem
openssl rsa -in chaves/jwt-privada.pem -pubout -out chaves/jwt-publica.pem
```

A pasta `chaves/` está no `.gitignore`. **A chave privada nunca vai para o GitHub.**

## Testes

```bash
./mvnw test
```

A coleção do Postman simula a Gateway, chamando o serviço direto em `http://localhost:8081`:

| # | Cenário | Esperado |
|---|---|---|
| 1 | Administrador ativo, sem fiscal nem UC | 201, token sem `ucId` |
| 2 | Fiscal ativo com `ucId` | 201, token com `ucId` |
| 3 | Usuário comum ativo | 201 |
| 4 | Usuário inativo | 401 |
| 5 | Fiscal inativo | 401 |
| 6 | `USUARIO` com `ucId` | 422 |
| 7 | Fiscal ativo sem `ucId` | 422 |
| 8 | Sem `login` | 400 com a lista de campos |
| 9 | Perfil inexistente | 400 |
| 10 | Introspecção de token válido | `ativo: true`, com `ucId` |
| 11 | Introspecção de token adulterado | `ativo: false` |
| 12 | `GET /.well-known/jwks.json` | `n` e `e`, sem `d` |
| 13 | `GET /qualquer-coisa` | 403 |
