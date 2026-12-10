# lkd-injecao-dependencia-2-java · Injeção de dependência no Spring Boot 4

[![CI](https://github.com/LeaoSomogyi/lkd-injecao-dependencia-2-java/actions/workflows/ci.yml/badge.svg)](https://github.com/LeaoSomogyi/lkd-injecao-dependencia-2-java/actions/workflows/ci.yml)

![Java 25](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![Spring Framework 7.1](https://img.shields.io/badge/Spring%20Framework-7.1-6DB33F?logo=spring&logoColor=white)
![MongoDB 8](https://img.shields.io/badge/MongoDB-8-47A248?logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-compose-2496ED?logo=docker&logoColor=white)
![k6](https://img.shields.io/badge/k6-load%20test-7D64FF?logo=k6&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

Este repositório é o **post #2** da série **"ASP.NET Core vs Spring Boot"** no LinkedIn. A ideia da série
**não é eleger um vencedor**: é mostrar, com código rodando, como cada stack resolve o mesmo problema e
onde cada uma brilha. Este é o lado **Java 25 + Spring Boot 4.2 (Spring MVC)**. O repo irmão, com o
**mesmo contrato HTTP e o mesmo formato de dados no MongoDB**, é o
[`lkd-injecao-dependencia-2-net`](https://github.com/LeaoSomogyi/lkd-injecao-dependencia-2-net) (.NET 10). O índice
da série e os textos dos posts ficam no [`lkd-java-vs-net-posts`](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts).

Tema deste post: **o container de injeção de dependência**. Os dois frameworks têm um no centro, mas com
filosofias opostas. No **Spring**, todo bean tem **nome**, o padrão é **singleton** e o container resolve
"magias" por você (proxies de escopo, `Map<String, T>`, `ObjectProvider`, condições declarativas). No
**ASP.NET Core**, o container é **mínimo e explícito**: você escolhe o lifetime em cada registro, ele
**valida o grafo no startup** e o que não existe nele (decorator, registro condicional) você monta à mão.

---

## Sumário

1. [O que este repo demonstra](#1-o-que-este-repo-demonstra)
2. [Arquitetura](#2-arquitetura)
3. [Como rodar](#3-como-rodar)
4. [Tour pelo código](#4-tour-pelo-código)
5. [Pegadinhas](#5-pegadinhas)
6. [Lado a lado com o ASP.NET Core](#6-lado-a-lado-com-o-aspnet-core)
7. [Testes](#7-testes)
8. [Performance (k6)](#8-performance-k6)
9. [Estrutura de pastas](#9-estrutura-de-pastas)
10. [Licença](#10-licença)

---

## 1. O que este repo demonstra

Seis peças, cada uma com um endpoint que deixa o comportamento do container **visível**:

1. **Lifetimes e a dependência cativa** (`GET /api/di/lifetimes`): singleton, `@RequestScope` e prototype
   injetados no mesmo controller e no mesmo service. O request scope chega como **proxy CGLIB** (muda a cada
   requisição); o prototype injetado num singleton é criado **uma vez só** e fica **cativo**. A saída
   correta, `ObjectProvider<T>`, aparece no mesmo JSON.
2. **Serviço por requisição** (`RequestContext` com o correlation id): `@RequestScope` preenchido por um
   `OncePerRequestFilter` e lido por peças **singleton** (o filtro, o `@RestControllerAdvice`, o controller),
   todas recebendo o proxy **por construtor**.
3. **Várias implementações da mesma interface** (`GET /api/products/{id}/price?policy=…`): políticas de preço
   escolhidas pelo **nome do bean**, com `Map<String, PricingPolicy>` e `@Qualifier("regular")`.
4. **Decorator de repository** (`GET /api/di/decorator`): `@Bean @Primary` + `@Qualifier`, sem nenhuma
   biblioteca extra. A cadeia é montada a partir das instâncias reais.
5. **Registro programático e introspecção do container** (`GET /api/di/registrations`): o **`BeanRegistrar`**
   (novo no Spring Framework 7), a leitura das definições no `ConfigurableListableBeanFactory` e a validação
   do grafo no refresh do contexto.
6. **Registro condicional por configuração**: a política `black-friday` só existe se
   `app.pricing.black-friday.enabled=true` (**`@ConditionalOnProperty`**). Bônus: **`@ConditionalOnMissingBean`**
   no relógio da aplicação (`Clock`).

E o item fixo da série, nos dois sentidos: **o que o Spring não tem pronto** (detectar a dependência cativa no
startup, que o .NET faz com `ValidateScopes`) foi escrito à mão em
[`CaptiveDependencyDetector`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/container/CaptiveDependencyDetector.java).
Veja a [seção 6](#o-que-o-spring-não-tem-pronto-e-tudo-bem).

Por baixo, o mesmo domínio do post #1: **MVC + Repository**, **Spring Data MongoDB**, documento no Mongo
**byte a byte compatível** com o app .NET (sem `_class`, `price` em `decimal128`, `createdAt` em `date` UTC),
**ProblemDetail (RFC 9457)** com `correlationId`, **API key** nas escritas, **Swagger** e **k6**.

---

## 2. Arquitetura

### Camadas (com o decorator)

```mermaid
flowchart LR
    Client([Cliente HTTP])

    subgraph Web["Camada web"]
        direction TB
        F[CorrelationIdFilter<br/><i>OncePerRequestFilter, @Order 0</i>]
        I[ApiKeyInterceptor<br/><i>/api/products/**</i>]
        PC[ProductController]
        DC[DiController]
        ADV[GlobalExceptionHandler<br/><i>@RestControllerAdvice</i>]
    end

    subgraph App["Aplicação"]
        direction TB
        PS[ProductService]
        PRS[PricingService]
        POL{{"Map&lt;String, PricingPolicy&gt;<br/>regular · black-friday · clearance"}}
    end

    subgraph Repo["Repository (interface do domínio)"]
        direction TB
        CR[CountingProductRepository<br/><i>@Bean @Primary · decorator</i>]
        MR[MongoProductRepository<br/><i>@Repository mongoProductRepository</i>]
        SD[SpringDataProductRepository<br/><i>MongoRepository gerado em runtime</i>]
        CR --> MR --> SD
    end

    DB[(MongoDB<br/>lkd.products)]

    Client --> F --> I --> PC
    F --> DC
    PC --> PS --> CR
    PC --> PRS --> CR
    PRS --> POL
    DC -. lê a cadeia .-> CR
    SD --> DB
```

### Quem recebe o quê (grafo de dependências, com o escopo no rótulo)

```mermaid
flowchart TB
    DC["DiController<br/>(singleton)"]
    LS["LifetimeService<br/>(singleton)"]
    CF["CorrelationIdFilter<br/>(singleton)"]
    GEH["GlobalExceptionHandler<br/>(singleton)"]
    PRS["PricingService<br/>(singleton)"]
    PS["ProductService<br/>(singleton)"]

    SP["SingletonProbe<br/>(singleton)"]
    SCP["ScopedProbe<br/>(request · proxy CGLIB)"]
    TP["TransientProbe<br/>(prototype)"]
    OP["ObjectProvider&lt;TransientProbe&gt;"]
    RC["RequestContext<br/>(request · proxy CGLIB)"]
    CR["CountingProductRepository<br/>(singleton · @Primary)"]
    MR["MongoProductRepository<br/>(singleton · mongoProductRepository)"]
    RM["RepositoryMetrics<br/>(singleton)"]
    POL["regular · clearance<br/>(BeanRegistrar)<br/>black-friday<br/>(@ConditionalOnProperty)"]
    CLK["Clock<br/>(@ConditionalOnMissingBean)"]

    DC --> SP
    DC --> SCP
    DC == "cativa" ==> TP
    DC --> OP -. "novo a cada getObject()" .-> TP
    DC --> LS
    DC --> RC
    DC --> CR
    LS --> SP
    LS --> SCP
    LS == "cativa" ==> TP
    CF --> RC
    GEH --> RC
    PRS -- "Map&lt;String, PricingPolicy&gt; + @Qualifier(regular)" --> POL
    PRS --> CR
    PS --> CR
    PS --> CLK
    CR -- "@Qualifier(mongoProductRepository)" --> MR
    CR --> RM
```

### Formato no MongoDB (compartilhado com o .NET)

Banco `lkd`, coleção `products`, idêntico ao post #1:

```js
{
  _id: ObjectId("665f1f77bcf86cd799439011"),
  name: "Teclado",
  sku: "KB-001",
  price: NumberDecimal("199.90"),
  stock: 10,                           // int32
  createdAt: ISODate("2026-12-08T01:00:00.123Z")
}
```

Sem `_class`: o `DefaultMongoTypeMapper(null)` em [`MongoConfig`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/config/MongoConfig.java) desliga a chave de tipo.

---

## 3. Como rodar

**Pré-requisito: só Docker** (com Docker Compose v2). Nada de JDK ou Maven na máquina.

```bash
git clone https://github.com/LeaoSomogyi/lkd-injecao-dependencia-2-java.git
cd lkd-injecao-dependencia-2-java
docker compose up --build
```

A API sobe em **http://localhost:8081** (o repo .NET usa a 8082, então dá para rodar os dois juntos).

**Swagger UI: http://localhost:8081/swagger** (documento OpenAPI em
[`/openapi/v1.json`](http://localhost:8081/openapi/v1.json)). Para testar uma escrita por lá:

1. Clique em **Authorize**.
2. Informe `lkd-demo-key`, confirme em **Authorize** e feche a janela.
3. Abra `POST /api/products`, clique em **Try it out** e em **Execute** (o corpo de exemplo já vem preenchido).

| Variável | Default | Para quê |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/lkd` (no compose: `mongodb://mongo:27017/lkd`) | conexão com o Mongo |
| `APP_API_KEY` | `lkd-demo-key` | chave exigida em POST/PUT/DELETE |
| `APP_PRICING_BLACK_FRIDAY_ENABLED` | `true` (no compose: `${BLACK_FRIDAY_ENABLED:-true}`) | peça 6: registra ou não a política `black-friday` |

### Testando todos os endpoints com `curl`

```bash
BASE=http://localhost:8081
KEY=lkd-demo-key

# Health
curl -s $BASE/health

# --- Peças 1 e 2: lifetimes + RequestContext ----------------------------------
# Chame DUAS vezes e compare: "scoped" muda, "singleton" não, e "transient.controller" NÃO muda (cativa!)
curl -s -H 'X-Correlation-Id: demo-1' $BASE/api/di/lifetimes | jq
curl -s -H 'X-Correlation-Id: demo-2' $BASE/api/di/lifetimes | jq

# --- CRUD ------------------------------------------------------------------------
# 401 ProblemDetail: escrita sem API key
curl -si -X POST $BASE/api/products -H 'Content-Type: application/json' \
  -d '{"name":"Teclado","sku":"KB-001","price":199.90,"stock":10}'

# 400 ProblemDetail com "errors" por campo
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"","sku":"","price":0,"stock":-1}' | jq

# 201 + Location
ID=$(curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado","sku":"KB-001","price":199.90,"stock":10}' | jq -r .id)

curl -s $BASE/api/products | jq
curl -s $BASE/api/products/$ID | jq
curl -s -X PUT $BASE/api/products/$ID -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado mecânico","sku":"KB-001","price":249.90,"stock":5}' | jq
curl -s $BASE/api/products/000000000000000000000000 | jq      # 404 ProblemDetail

# --- Peça 3: várias implementações (o nome do bean é a chave) -------------------
curl -s "$BASE/api/products/$ID/price" | jq                         # sem policy -> regular
curl -s "$BASE/api/products/$ID/price?policy=black-friday" | jq     # 30%
curl -s "$BASE/api/products/$ID/price?policy=clearance" | jq        # 50%
curl -s "$BASE/api/products/$ID/price?policy=natal" | jq            # 400 "Unknown pricing policy"

# --- Peça 4: decorator ---------------------------------------------------------------
curl -s $BASE/api/di/decorator | jq

# --- Peça 5: registros do container --------------------------------------------------
curl -s $BASE/api/di/registrations | jq

# DELETE (204)
curl -si -X DELETE $BASE/api/products/$ID -H "X-Api-Key: $KEY"
```

Exemplo de `/api/di/lifetimes` (duas chamadas seguidas):

```jsonc
// 1ª chamada
{ "stack": "spring-boot-4", "requestId": "demo-1",
  "singleton": { "controller": "1a2b3c4d", "service": "1a2b3c4d", "same": true },
  "scoped":    { "controller": "9f8e7d6c", "service": "9f8e7d6c", "same": true },
  "transient": { "controller": "aa11bb22", "service": "cc33dd44", "same": false },
  "transientFromProvider": { "first": "ee55ff66", "second": "0011aabb", "same": false },
  "created": { "singleton": 1, "scoped": 1, "transient": 4 } }
// 2ª chamada: scoped mudou; transient.controller/service continuam aa11bb22/cc33dd44 (cativos);
// created.transient cresceu só 2 (as duas do ObjectProvider)
```

### Liga/desliga da peça 6 (registro condicional)

```bash
BLACK_FRIDAY_ENABLED=false docker compose up -d app

curl -s "$BASE/api/products/$ID/price?policy=black-friday" | jq .detail
# "Pricing policy 'black-friday' does not exist. Available: clearance, regular."
curl -s $BASE/api/di/registrations | jq '[.services[].name]'   # sem "black-friday"

docker compose up -d app    # volta ao padrão (ligada)
```

O comando é **o mesmo nos dois repos**: cada `docker-compose.yml` traduz `BLACK_FRIDAY_ENABLED` para a chave
da sua stack (`APP_PRICING_BLACK_FRIDAY_ENABLED` aqui, `App__Pricing__BlackFriday__Enabled` no .NET).

Para derrubar tudo (inclusive o volume do Mongo): `docker compose down -v`.

---

## 4. Tour pelo código

Base: `src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/`.

| Peça | Arquivo | O que faz |
|---|---|---|
| 1. Sondas | [`lifetime/SingletonProbe.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/lifetime/SingletonProbe.java), [`ScopedProbe.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/lifetime/ScopedProbe.java), [`TransientProbe.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/lifetime/TransientProbe.java) | Um `id` de 8 hex gerado no construtor e um contador estático de instâncias. `@Component` / `@RequestScope` / `@Scope(SCOPE_PROTOTYPE)`. |
| 1. Segundo consumidor | [`lifetime/LifetimeService.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/lifetime/LifetimeService.java) | Singleton que recebe as mesmas três sondas, para comparar com o controller. |
| 1, 4, 5. Endpoints didáticos | [`controller/DiController.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/controller/DiController.java) | `/lifetimes` (com `ObjectProvider<TransientProbe>`), `/decorator` (cadeia a partir das instâncias, com `ClassUtils.getUserClass`) e `/registrations`. |
| 2. Contexto por requisição | [`context/RequestContext.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/context/RequestContext.java) | `@Component @RequestScope` com o `correlationId`. |
| 2. Quem preenche | [`context/CorrelationIdFilter.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/context/CorrelationIdFilter.java) | `OncePerRequestFilter` singleton com o `RequestContext` no construtor. `@Order(0)`: precisa rodar depois do `RequestContextFilter` do Boot (-105). Também popula o MDC. |
| 2. Quem lê (singleton) | [`web/GlobalExceptionHandler.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/web/GlobalExceptionHandler.java) | `@RestControllerAdvice` com o `RequestContext` no construtor; põe o `correlationId` em todo ProblemDetail. |
| 3. Políticas | [`pricing/`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/pricing) | `PricingPolicy` + `Regular` (0%), `BlackFriday` (30%), `Clearance` (50%). |
| 3. Escolha por nome | [`service/PricingService.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/service/PricingService.java) | `Map<String, PricingPolicy>` (nome do bean → bean) + `@Qualifier("regular")`. Valida a política antes de buscar o produto; arredonda com `HALF_UP`. |
| 4. Decorator | [`repository/CountingProductRepository.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/repository/CountingProductRepository.java) + [`config/RepositoryConfig.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/config/RepositoryConfig.java) | `@Bean @Primary` que recebe `@Qualifier("mongoProductRepository")` e o [`RepositoryMetrics`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/repository/RepositoryMetrics.java). |
| 4. Repository de verdade | [`repository/MongoProductRepository.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/repository/MongoProductRepository.java) / [`ProductRepository.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/repository/ProductRepository.java) / [`SpringDataProductRepository.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/repository/SpringDataProductRepository.java) | Interface do domínio + implementação que delega ao Spring Data. |
| 5. Registro programático | [`config/PricingPoliciesRegistrar.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/config/PricingPoliciesRegistrar.java) + [`config/PricingConfig.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/config/PricingConfig.java) | `BeanRegistrar.register(BeanRegistry, Environment)` registra `regular` e `clearance`; `@Import` liga ao contexto. |
| 5. Introspecção | [`service/ContainerIntrospectionService.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/service/ContainerIntrospectionService.java) | Percorre `getBeanDefinitionNames()`, filtra o pacote da aplicação, normaliza o escopo, trata os proxies `scopedTarget.`. |
| 5. Validação do grafo | [`application.yml`](src/main/resources/application.yml) | `spring.main.allow-circular-references: false` explícito (padrão desde o Boot 2.6). |
| 6. Condicional | [`pricing/BlackFridayPricingPolicy.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/pricing/BlackFridayPricingPolicy.java) | `@Component("black-friday")` + `@ConditionalOnProperty(prefix = "app.pricing.black-friday", name = "enabled", havingValue = "true")`. |
| 6. Bônus | [`config/ClockConfig.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/config/ClockConfig.java) | `@Bean @ConditionalOnMissingBean Clock`. Usado no `createdAt` do [`ProductService`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/service/ProductService.java). |
| Feito à mão | [`CaptiveDependencyDetector.java`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/container/CaptiveDependencyDetector.java) (em `src/test`) | Aponta singletons que seguram um prototype, usando `getDependenciesForBean`. |
| API key | [`web/ApiKeyInterceptor.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/web/ApiKeyInterceptor.java) + [`config/WebConfig.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/config/WebConfig.java) | `HandlerInterceptor` em `/api/products/**`, só POST/PUT/DELETE, comparação em tempo constante. |
| OpenAPI | [`config/OpenApiConfig.java`](src/main/java/br/com/leaosomogyi/lkd/injecaodependencia/config/OpenApiConfig.java) | Título, versão, esquema `ApiKey`. O `policy` do `/price` sai com `enum` no documento. |

### Por que eu não decoro o `MongoRepository` direto

No post #1, `ProductRepository extends MongoRepository<Product, String>`. Para decorar isso, o
`CountingProductRepository` teria que implementar **todos** os métodos de `CrudRepository`,
`ListCrudRepository`, `PagingAndSortingRepository`, `QueryByExampleExecutor`... (dezenas), quase todos só para
delegar. A saída é a mesma do .NET: uma **interface pequena do domínio** (`ProductRepository`, cinco operações)
e uma implementação (`MongoProductRepository`) que usa o Spring Data por dentro. O decorator implementa só as
cinco. Bônus: a interface do Spring Data (`SpringDataProductRepository`) **não** estende a do domínio, senão
viraria mais um candidato para injeção por tipo e brigaria com o `@Primary`.

---

## 5. Pegadinhas

1. **Prototype em singleton = dependência cativa.** `@Scope("prototype")` significa "novo a cada vez que o
   container é consultado", e um singleton consulta o container **uma vez**, na criação. Resultado: o
   `transient.controller` do `/api/di/lifetimes` **nunca muda**, e o Spring não avisa. As saídas:
   `ObjectProvider<T>` (usado aqui, `getObject()` a cada uso), um método `@Lookup`, ou `@Scope(value = "prototype",
   proxyMode = ScopedProxyMode.TARGET_CLASS)` (um proxy que cria uma instância nova a CADA chamada de método,
   o que raramente é o que se quer). **Não corrigi de propósito: é o exemplo.**
2. **`@RequestScope` fora de uma requisição → `ScopeNotActiveException`.** O escopo de request só existe depois
   que o `RequestContextFilter` do Boot (order -105) publica a requisição no `RequestContextHolder`. No post #1 o
   filtro de correlation id era `HIGHEST_PRECEDENCE`; aqui, como ele **escreve no `RequestContext`**, isso
   quebraria. Por isso `@Order(0)`. Pelo mesmo motivo, chamar o proxy num `@Scheduled` ou numa thread própria
   explode.
3. **O proxy do escopo é uma subclasse CGLIB.** A classe e os métodos não podem ser `final` (cuidado com `record`
   e com classes Kotlin), e `getClass()` devolve `ScopedProbe$$SpringCGLIB$$0`. Use `ClassUtils.getUserClass(...)`
   (é o que o `/api/di/decorator` e o `/api/di/registrations` fazem: qualquer bean pode chegar "embrulhado"
   num proxy, por exemplo o de tradução de exceções de um `@Repository`).
   O proxy é criado via Objenesis, sem chamar o construtor, então ele não conta no `created.scoped`.
4. **`BeanRegistrar` é novo (Spring Framework 7):** `org.springframework.beans.factory.BeanRegistrar`, método
   `register(BeanRegistry registry, Environment env)`, ligado com `@Import`. Ele roda na fase de **registro de
   definições**, antes de qualquer bean existir: dá para usar `if`, laço e `env`, mas não dá para pedir beans.
5. **Dois beans do mesmo tipo sem desempate → `NoUniqueBeanDefinitionException` no startup.** Tire o `@Primary`
   do decorator e o `ProductService` não sobe. É o "último registro vence" do .NET, só que explícito.
6. **`@WebMvcTest` não carrega `@Component` comum** (nem o springdoc, lição do post #1). O `RequestContext` entra
   por `@Import` no teste, senão o filtro e o advice não têm o que injetar e o contexto não sobe. E `@MockBean`
   não existe mais: é `@MockitoBean`.
7. **`@ConditionalOnProperty` sem `matchIfMissing`:** propriedade ausente = bean ausente. Com
   `havingValue = "true"`, `"false"`, `"yes"` ou qualquer outra coisa também desliga. O `Map<String, PricingPolicy>`
   e o `@Qualifier("regular")` continuam funcionando sem o bean (testado).
8. **Env var com hífen.** A regra canônica do relaxed binding **remove** o hífen: `app.pricing.black-friday.enabled`
   vira `APP_PRICING_BLACKFRIDAY_ENABLED`. Para não depender disso, o `application.yml` usa um placeholder
   explícito: `enabled: ${APP_PRICING_BLACK_FRIDAY_ENABLED:true}`.
9. **`@ConditionalOnMissingBean` fora de auto-configuration depende da ordem de registro.** Ele só enxerga as
   definições registradas **antes**. Funciona aqui porque ninguém mais declara um `Clock`; nos testes, o relógio
   fixo é registrado antes da `ClockConfig`. Em biblioteca, coloque o default numa auto-configuration.
10. **springdoc deduz 200 para POST/DELETE** (lição do post #1): `@ApiResponse(responseCode = "201", useReturnTypeSchema = true)`
    e `@ApiResponse(responseCode = "204")`.

---

## 6. Lado a lado com o ASP.NET Core

| Conceito | Spring Boot 4 (este repo) | ASP.NET Core 10 (repo irmão) |
|---|---|---|
| Lifetimes | singleton (padrão) / `@RequestScope` / `@Scope("prototype")` | `AddSingleton` / `AddScoped` / `AddTransient` (sem padrão: você escolhe) |
| Request scope em singleton | **proxy CGLIB** injetado por construtor | proibido (`ValidateScopes`): method injection no `InvokeAsync` ou `HttpContext.RequestServices` |
| Controller | singleton | criado por requisição (`DefaultControllerActivator`) |
| "Um novo a cada uso" | `ObjectProvider<T>.getObject()` / `@Lookup` | `IServiceProvider.GetRequiredService<T>()` / `Func<T>` (service locator) |
| Várias implementações por chave | nome do bean + `Map<String, T>` + `@Qualifier` | keyed services + `[FromKeyedServices]` + `GetKeyedService<T>(key)` |
| Qual implementação ganha | `@Primary` (explícito) | "último registro vence" (implícito); `IEnumerable<T>` traz todos |
| Decorator | `@Bean @Primary` + `@Qualifier` (declarativo) | factory no registro (`sp => new Decorator(...)`) ou Scrutor |
| Registro programático | `BeanRegistrar` / `@Bean` | extension method `AddXxx()` em `IServiceCollection` |
| Introspecção | `ConfigurableListableBeanFactory.getBeanDefinitionNames()` | o próprio `IServiceCollection` (lista de `ServiceDescriptor`) |
| Validação do grafo | refresh do contexto (singletons criados no startup) | `ValidateOnBuild` |
| Detecção de cativa | não existe → [`CaptiveDependencyDetector`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/container/CaptiveDependencyDetector.java) à mão | `ValidateScopes` |
| Registro condicional | `@ConditionalOnProperty` | `if (configuration.GetValue(...))` no `AddPricingPolicies` |
| Default que recua | `@ConditionalOnMissingBean` | `TryAddSingleton` / `TryAdd*` |
| Por ambiente | `@Profile("dev")` | `builder.Environment.IsDevelopment()` |
| Nome do registro | todo bean tem um | só os keyed (`ServiceKey`) |
| Service "padrão" da série | singleton | scoped |

### O que o Spring não tem pronto (e tudo bem)

O container do .NET, com `ValidateScopes` + `ValidateOnBuild`, **recusa no startup** um serviço scoped
injetado num singleton (`Cannot consume scoped service ... from singleton ...`). O Spring não tem equivalente:
um prototype injetado num singleton (sem proxy) vira cativo **em silêncio**. A boa notícia é que o container do
Spring é **inspecionável**: o `beanFactory.getDependenciesForBean(name)` diz quem foi injetado em quem, e cada
`BeanDefinition` diz o escopo. Com isso, o
[`CaptiveDependencyDetector`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/container/CaptiveDependencyDetector.java)
(~60 linhas, em `src/test`) aponta `diController -> transientProbe` e `lifetimeService -> transientProbe`, e
ignora o `scopedProbe` (que chega como proxy e não é cativo). Rodar isso num teste com `@SpringBootTest` vira
uma "regra de arquitetura" barata.

> No repo .NET, a seção **"O que o .NET não tem pronto (e tudo bem)"** mostra o outro sentido: registro
> condicional (`@ConditionalOnProperty`) e decorator (`@Primary` + `@Qualifier`) feitos à mão.

---

## 7. Testes

Nenhum teste depende de Mongo no ar. O job `docker-smoke` do CI cobre o Mongo de verdade.

| Teste | Tipo | Cobre |
|---|---|---|
| [`DependencyInjectionApiTest`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/DependencyInjectionApiTest.java) | `@SpringBootTest` + MockMvc | lifetimes (scoped muda entre requisições, **transient no controller NÃO muda**, provider sempre novo, `created.transient` +2), `RequestContext` com o header (e UUID quando ausente/inseguro), `correlationId` no ProblemDetail, `/price` (30% → 139.93, 50%, padrão `regular`, 400 com a mensagem exata antes do 404), `/decorator` (cadeia e contagem), `/registrations` (3 lifetimes, `black-friday`, decorator, proxy de escopo tratado, controllers/configs fora) |
| [`CaptiveDependencyDetectorTest`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/container/CaptiveDependencyDetectorTest.java) | `@SpringBootTest` | o detector aponta `diController -> transientProbe` e `lifetimeService -> transientProbe`, e não aponta `scopedProbe`/`requestContext` |
| [`ContainerValidationTest`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/container/ContainerValidationTest.java) | `ApplicationContextRunner` | ciclo por construtor derruba o startup (`BeanCurrentlyInCreationException`); prototype em singleton passa em silêncio e é o mesmo objeto entre dois `getBean` |
| [`ConditionalRegistrationTest`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/container/ConditionalRegistrationTest.java) | `ApplicationContextRunner` | `black-friday` ausente sem a propriedade, com `false` e com `yes`; presente com `true`; `BeanRegistrar` registra `regular`/`clearance`; `PricingService` funciona sem a black-friday; **bônus**: `Clock` fixo registrado antes faz o `@ConditionalOnMissingBean` recuar |
| [`ProductControllerTest`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/controller/ProductControllerTest.java) | `@WebMvcTest` + `@MockitoBean` | contrato do CRUD, 401/400/404/500 ProblemDetail, `/price` sem API key |
| [`OpenApiTest`](src/test/java/br/com/leaosomogyi/lkd/injecaodependencia/config/OpenApiTest.java) | `@SpringBootTest` | documento, esquema `ApiKey` só nas escritas, 201/204, `enum` do `policy`, redirect do `/swagger` |

Nos testes `@SpringBootTest`, o bean `mongoProductRepository` é trocado por um fake em memória com
**`@TestBean`** (Spring Framework 6.2+), **por baixo do decorator**: a cadeia vira
`["CountingProductRepository", "InMemoryProductRepository"]`, igual ao repo .NET. O smoke test, com o Mongo de
verdade, confere `["CountingProductRepository", "MongoProductRepository"]`.

Com JDK 25 e Maven 3.9 instalados:

```bash
mvn verify
```

Ou só com Docker, sem instalar nada:

```bash
docker run --rm -v "$PWD":/workspace -w /workspace maven:3.9-eclipse-temurin-25 mvn -B verify
```

Smoke test do contrato HTTP (o **mesmo script** nos dois repos), com o compose de pé:

```bash
docker compose up --build -d --wait mongo app
BASE_URL=http://localhost:8081 ./scripts/smoke.sh
```

> O build da imagem (`Dockerfile`) usa `-DskipTests` de propósito: a imagem não depende de nada além do código.

---

## 8. Performance (k6)

O script [`perf/load.js`](perf/load.js) é **idêntico** nos dois repos (só muda o ambiente, via env). O objetivo é
medir o **custo da resolução de dependências por requisição**:

1. **setup**: espera o `/health`, cria **50 produtos** (com API key) e descobre o `stack` pelo `/api/di/lifetimes`;
2. **cenário** `constant-vus`: **50 VUs por 30s**; cada iteração faz:
   - `GET /api/products/{id}`: passa pelo decorator (e pelo Mongo);
   - `GET /api/products/{id}/price?policy=<aleatória>`: resolve a política pelo nome (`Map` aqui, keyed service no .NET);
   - `GET /api/di/lifetimes`: cria a sonda e o `RequestContext` de request scope e **duas** prototypes por chamada;
3. **thresholds** de p95 < 250 ms por endpoint e taxa de erro < 1%;
4. **summary** com `avg`, `p(50)`, `p(95)`, `p(99)` no stdout e em `perf/results/summary-spring-boot-4.json`.

```bash
# 1) suba o app (se ainda não estiver de pé)
docker compose up --build -d

# 2) rodada "fria" (JVM recém-iniciada, JIT ainda aquecendo)
docker compose --profile perf run --rm k6

# 3) rodada "quente" (mesmo container, logo em seguida)
docker compose --profile perf run --rm k6
```

**Como interpretar:**

- NÃO é benchmark definitivo de Java vs .NET. Compare **p95/p99** (cauda), não só a média.
- A diferença estrutural que o teste expõe: no Spring, quase tudo é singleton e criado no startup; por
  requisição nascem só os beans de request scope (via proxy) e o que você pedir ao `ObjectProvider`. No .NET,
  por requisição nascem o controller, os services scoped e os transients.
- A **primeira rodada** inclui o aquecimento do JIT. Compare fria com fria e quente com quente.
- Rode **na mesma máquina**, um app por vez, com os **mesmos limites** (`cpus: "2"`, `mem_limit: 1g`).

### Resultados

Medido em 10/12/2026 num Apple M5 (10 núcleos, 16 GB), macOS 27.2.1, Docker 29.9.3 (VM com ~8 GB), Java 25.0.5 / Spring Boot 4.2.0, MongoDB 8.3.17, k6 2.4.0, notebook na tomada.

**Rodada fria e rodada quente** (uma medição de cada, no mesmo container, banco zerado antes da fria; latências em ms; `req/s` é por endpoint):

| Cenário | Endpoint | avg | p50 | p95 | p99 | req/s |
|---|---|---|---|---|---|---|
| Frio | `GET /api/products/{id}` | 10,01 | 2,32 | 75,66 | 87,53 | 1.665 |
| Frio | `GET /api/products/{id}/price` | 10,39 | 2,32 | 75,86 | 87,24 | 1.665 |
| Frio | `GET /api/di/lifetimes` | 7,40 | 1,41 | 71,36 | 84,05 | 1.665 |
| Quente | `GET /api/products/{id}` | 3,01 | 1,10 | 5,12 | 58,40 | 5.875 |
| Quente | `GET /api/products/{id}/price` | 3,15 | 1,11 | 5,99 | 59,34 | 5.875 |
| Quente | `GET /api/di/lifetimes` | 2,24 | 0,75 | 3,40 | 56,14 | 5.875 |

Na rodada fria, 2 requisições falharam: são o `/health` do setup esperando o app subir, fora da carga (todos os checks passaram). Essa espera entra no tempo total do k6, então o `req/s` frio fica um pouco subestimado.

**Número usado no [artigo da série](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts/tree/main/posts/02-injecao-dependencia)** (carga inteira, os 3 endpoints juntos): mediana das rodadas 2 a 5 (a 1ª é warmup e foi descartada), com o banco zerado entre rodadas, medida em 07/12/2026.

| req/s | p50 | p95 | p99 | req/s (mín–máx) | p99 (mín–máx) |
|---|---|---|---|---|---|
| 5.888 | 1,68 ms | 72,58 ms | 84,53 ms | 5.637–6.231 | 83,99–84,95 ms |

> Nesta medição, a carga inteira fez 4.996 req/s na rodada fria e 17.626 req/s na quente. O número do artigo fica mais perto da rodada **fria**.

---

## 9. Estrutura de pastas

```text
lkd-injecao-dependencia-2-java/
├── .github/workflows/ci.yml        # build + testes, depois compose + smoke test
├── Dockerfile                      # multi-stage: maven:3.9-eclipse-temurin-25 → eclipse-temurin:25-jre
├── docker-compose.yml              # mongo:8 + app (8081) + k6 (profile "perf")
├── pom.xml                         # Spring Boot 4.2.0, Java 25, springdoc 3.2.1
├── perf/
│   ├── load.js                     # script k6 (idêntico ao do repo .NET)
│   └── results/                    # summaries gerados pelo k6
├── scripts/
│   └── smoke.sh                    # smoke test do contrato HTTP (idêntico ao do repo .NET)
└── src/
    ├── main/
    │   ├── java/br/com/leaosomogyi/lkd/injecaodependencia/
    │   │   ├── LkdInjecaoDependenciaApplication.java
    │   │   ├── config/             # PricingConfig + PricingPoliciesRegistrar (BeanRegistrar), RepositoryConfig (decorator),
    │   │   │                       # ClockConfig (@ConditionalOnMissingBean), WebConfig, MongoConfig, OpenApiConfig
    │   │   ├── context/            # RequestContext (@RequestScope), CorrelationIdFilter
    │   │   ├── controller/         # ProductController, DiController, HealthController
    │   │   ├── domain/             # Product (@Document "products")
    │   │   ├── dto/                # requests/responses (produto, preço, lifetimes, decorator, registrations)
    │   │   ├── lifetime/           # SingletonProbe, ScopedProbe, TransientProbe, LifetimeService
    │   │   ├── pricing/            # PricingPolicy + Regular, BlackFriday (@ConditionalOnProperty), Clearance
    │   │   ├── repository/         # ProductRepository (domínio), MongoProductRepository, CountingProductRepository,
    │   │   │                       # RepositoryMetrics, SpringDataProductRepository
    │   │   ├── service/            # ProductService, PricingService, ContainerIntrospectionService
    │   │   └── web/                # ApiKeyInterceptor, GlobalExceptionHandler
    │   └── resources/
    │       └── application.yml
    └── test/java/br/com/leaosomogyi/lkd/injecaodependencia/
        ├── AbstractApplicationTest.java       # @SpringBootTest + @TestBean (fake por baixo do decorator)
        ├── DependencyInjectionApiTest.java
        ├── config/OpenApiTest.java
        ├── container/                          # CaptiveDependencyDetector (+ teste), ContainerValidationTest,
        │                                       # ConditionalRegistrationTest
        ├── controller/ProductControllerTest.java
        └── repository/InMemoryProductRepository.java
```

---

## 10. Licença

Distribuído sob a licença **MIT**. Veja [`LICENSE`](LICENSE).

Feito por **Leão Somogyi** ([@LeaoSomogyi](https://github.com/LeaoSomogyi)) como parte da série *ASP.NET Core vs Spring Boot*.
