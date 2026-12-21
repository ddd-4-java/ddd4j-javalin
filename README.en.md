<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j-javalin"><img src="https://raw.githubusercontent.com/ddd-4-java/ddd4j-javalin/4582919813642bdaf60e1630558893eb5d2b6205/docs/assets/brand/ddd4j-javalin-logo.png" width="100" alt="DDD4J Javalin"></a>
</p>

<h1 align="center">DDD4J Javalin</h1>

<p align="center"><strong>Build HTTP APIs with Javalin. Wire domain services, repositories and event handlers with Guice.</strong></p>

<p align="center">
  <a href="#versions"><img src="https://img.shields.io/badge/Java-17%20%7C%2021-ED8B00" alt="Java 17 / 21"></a>
  <a href="#versions"><img src="https://img.shields.io/badge/Javalin-6.7%20%7C%207.1%20%7C%207.2-1C60D3" alt="Javalin 6.7 / 7.1 / 7.2"></a>
  <a href="#samples"><img src="https://img.shields.io/badge/Sample%20modules-26-008C86" alt="26 sample modules"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="#versions">Versions</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="#orders">Orders</a> ·
  <a href="#stores">Persistence</a> ·
  <a href="#samples">Examples</a> ·
  <a href="#modules">Modules</a> ·
  <a href="#integration">Integration</a> ·
  <a href="#community">Contributing</a>
</p>

**DDD4J Javalin** brings [DDD4J](https://github.com/ddd-4-java/ddd4j) aggregates, commands and domain events to [Javalin](https://javalin.io/). Routes handle HTTP requests, application services define transaction boundaries, and [Guice](https://github.com/google/guice) binds repository interfaces to implementations.

What happens to an existing order when the catalog price changes? [Place an order](#orders) and try two price updates to see how price snapshots, reserved stock and payment retries work. Replay the same requests with JPA, MyBatis, MyBatis-Plus, Panache or R2DBC.

<p align="center">
  <img src="assets/ddd4j-javalin-layers.svg" width="100%" alt="The Javalin application owns routes and transactions. DDD4J Javalin wires adapters with Guice. DDD4J defines aggregates, repositories and events.">
</p>

<a id="versions"></a>

## Choose a version branch

**`master` is the project overview.** The modules and examples below live on the three maintenance branches. Choose a row for your JDK and dependencies, then open its guide. Each branch has a guide in both languages.

| Branch guide | JDK | Javalin | Jetty | Guice | DDD4J | Maven Wrapper |
| --- | --- | --- | --- | --- | --- | --- |
| [`feature/7.2.x`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.en.md) | 21 | 7.2.3 | 12.1.13 | 7.0.0 | 3.0.x | 4.0.0-rc-6 |
| [`feature/7.1.x`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.en.md) | 17 | 7.1.0 | 12.1.13 | 7.0.0 | 2.0.x | 3.9.16 |
| [`feature/6.7.x`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.en.md) | 17 | 6.7.0 | 11.0.26 | 5.1.0 | 1.0.x | 3.9.16 |

- **7.2.x** targets JDK 21 and DDD4J 3. The JPA and Panache examples use `jakarta.persistence`. Use the bundled `./mvnw` for Maven 4, POM 4.1.0 and `<subprojects>`.
- **7.1.x** runs Javalin 7, Jetty 12 and Guice 7 on JDK 17. It shares the `config.routes` and `jakarta.persistence` APIs with 7.2.x and retains Maven 3 and DDD4J 2.
- **6.7.x** serves applications that still depend on Javalin 6, Guice 5 or DDD4J 1. Register routes with `config.router.mount(...)`. The JPA and Panache examples retain `javax.persistence`. This branch retains Jetty 11.0.26. Check the [Jetty security advisories](https://jetty.org/security.html) for the components you enable before deploying.

For a database-free `/ping` route, open the complete Java example for your branch. [7.2.x](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.en.md#quickstart) · [7.1.x](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.en.md#quickstart) · [6.7.x](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.en.md#quickstart)

<a id="quickstart"></a>

## Quickstart · Run the catalog service

The example uses `feature/7.2.x`. For JDK 17, change the first line to `branch=feature/7.1.x` or `branch=feature/6.7.x`. You need Bash, Docker, OpenSSL and curl. Configure Maven to resolve the DDD4J and Easy4J snapshots for that branch.

```bash
branch=feature/7.2.x
git clone --branch "$branch" --single-branch https://github.com/ddd-4-java/ddd4j-javalin.git
cd ddd4j-javalin
./mvnw -B -ntp -pl :ddd4j-javalin-sample-basic -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh basic 7070
```

`basic` uses MyBatis-Plus. The [launcher](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/run-local.sh) starts a dedicated `mysql:8.0.36` container with random passwords and publishes its database port on loopback. Keep this terminal open. Press Ctrl+C when finished to remove the temporary container and its data.

> The plain and CQRS demos trust the local `X-Tenant-Id` header and create tables automatically. Keep these settings confined to a local demo environment.

<a id="orders"></a>

## Follow an order through the API

### 1. Create a product, query a page and place an order

Once the service starts, run these commands in order in a second Bash terminal. All monetary values are in cents.

```bash
host=http://127.0.0.1:7070
api="$host/orders/catalog"
tenant='X-Tenant-Id: north'
json='Content-Type: application/json'
goods='{"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}'
order='{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'

curl -siS "$host/health/readiness"
curl -siS -H "$tenant" -H "$json" -d "$goods" "$api/goods/G1"
curl -siS -H "$tenant" "$api/goods?name=Lunch&page=1&size=1"
curl -siS -H "$tenant" -H "$json" -d "$order" "$api/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

Readiness returns `READY`. Both creation requests return `201`. The first page shows `total=1`. Two lunches at 1,250 cents each give order `T1` a `grossAmountCent` of 2,500 and a state of `AWAITING_PAYMENT`.

### 2. Change prices in bulk and check rollback and stock limits

```bash
sku="$api/goods/G1/skus"
curl -siS -H "$tenant" -H "$json" -d '{"skus":[{"skuCode":"S2","skuName":"Weekend","salePriceCent":900}]}' "$sku"
curl -siS -X PUT -H "$tenant" -H "$json" -d '{"prices":{"S1":1600,"MISSING":1}}' "$sku/prices"
curl -siS -H "$tenant" "$api/goods/G1"
curl -siS -X PUT -H "$tenant" -H "$json" -d '{"prices":{"S1":1600,"S2":800}}' "$sku/prices"
curl -siS -H "$tenant" "$api/orders/T1"
curl -siS -X PUT -H "$tenant" -H "$json" -d '{"stockMode":"LIMITED","stockLimit":2}' "$sku/S1/stock"
curl -siS -H "$tenant" "$sku/S1/stock"
curl -siS -H "$tenant" -H "$json" -d "$order" "$api/orders/T2"
```

| Action | Expected result |
| --- | --- |
| Reprice `S1` together with an unknown `MISSING` SKU | The request returns `404`. Read `G1` again to see `S1` still priced at 1,250 cents. |
| Update `S1` and `S2` together | The new prices are 1,600 and 800 cents. The `unitPriceCent` on the `T1` order line stays at 1,250. |
| Limit `S1` to two units and place `T2` | `T1` already reserves both. Stock shows `occupied=2` and `available=0`. The second order returns `409`. |

### 3. Retry payment, fulfill the order and check tenant isolation

```bash
pay="$api/orders/T1/payment"
for attempt in 1 2; do
  curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' -d '{"paidAmountCent":2500}' "$pay"
done
curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' -d '{"paidAmountCent":2501}' "$pay"
curl -siS -X POST -H "$tenant" "$api/orders/T1/fulfill"
curl -siS -H 'X-Tenant-Id: south' "$api/orders/T1"
```

Both identical payments return `200` and `CONFIRMED`. Changing the amount under the same key returns `409`. Fulfillment sets `fulfillmentState` to `FULFILLED`. A different tenant gets `404` for `T1`. To repeat the demo, use a fresh tenant or restart the temporary database.

<a id="stores"></a>

## Switch persistence behind the same order API

Press Ctrl+C in the first terminal and return to the repository root. Set `store` to any entry below. Each application packages one catalog repository implementation. Replay the [order requests](#orders) after startup. Source links below point to `feature/7.2.x`.

```bash
store=jpa
./mvnw -B -ntp -pl ":ddd4j-javalin-sample-$store" -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh "$store" 7070
```

| `store` | Trade session | What to look for |
| --- | --- | --- |
| [`jpa`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-jpa) | [JpaTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-jpa/src/main/java/io/ddd4j/javalin/sample/infrastructure/jpa/JpaTradeSession.java) | Entity mapping, pessimistic locks and rollback |
| [`mybatis`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis) | [MybatisTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatis/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatis/MybatisTradeSession.java) | Write an order and its lines in one SQL session |
| [`mybatisplus`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-mybatisplus) | [MybatisPlusTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatisplus/MybatisPlusTradeSession.java) | Load tenant-scoped aggregates and persist changed SKUs |
| [`panache`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-panache) | [PanacheTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-panache/src/main/java/io/ddd4j/javalin/sample/infrastructure/panache/PanacheTradeSession.java) | Use Quarkus enhancement, CDI and JTA for persistence while Javalin serves HTTP |
| [`r2dbc`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-r2dbc) | [R2dbcTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/javalin/sample/infrastructure/r2dbc/R2dbcTradeSession.java) | Start a transaction per subscription and release locks on cancellation |

### Trace a single order through the code

| Module suffix | Entry point | Responsibility |
| --- | --- | --- |
| `sample-bootstrap` | [CatalogApplication](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java) | Selects repositories, authentication and routes. |
| `sample-adapter-http` | [JavalinCatalogRoutes](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/javalin/JavalinCatalogRoutes.java) | Reads the tenant, path and body, then maps the result to HTTP. |
| `sample-app` | [CatalogService](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java) | Reads a quote, checks quantity and saves the order in one transaction. |
| `sample-domain` | [GoodsSpu](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java) | Owns SKUs, prices and stock limits. |
| `sample-app` | [CatalogOrderView](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/projection/CatalogOrderView.java) | Builds a replaceable read projection from the order snapshot. |

The other shared modules are `sample-client` for request and response contracts, `sample-infrastructure-common` for database support and `sample-testkit` for reusable test scenarios. Together with the four application modules above and five persistence implementations, they make up 12 shared modules.

<a id="samples"></a>

## More examples · Queries, authentication and events

The [Maven sample list](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/pom.xml) has 26 modules on each branch. Alongside the 12 shared modules are nine catalog applications supported by `run-local.sh` and five standalone examples.

### Nine catalog applications

[`basic`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-basic), [`cqrs`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-cqrs), [`satoken`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-satoken) and [`shiro`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-shiro) default to MyBatis-Plus. The other five entries are in the [persistence table](#stores). To try one of the first four, set `store` to its entry name in the [build and launch commands](#stores).

**Observe CQRS read lag.** Set `store=cqrs`, rebuild and start the app. On the fresh database repeat only [step 1](#orders). Creating `T1` returns `201`. The immediate read returns `404` because the projection has no entry yet. In the request terminal, rebuild the projection and read it again.

```bash
curl -siS -X POST -H "$tenant" "$api/projections/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

The query now returns `200` and `AWAITING_PAYMENT`. Rebuild again after payment to see `CONFIRMED` in the read model.

**Switch to session authentication.** When starting `satoken` or `shiro`, enter different temporary passwords for `writer` and `reader`. Follow the [catalog guide](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/README.md) to sign in. The principal supplies the tenant. Sa-Token demonstrates logout revocation. Shiro restores the previous thread subject after each request. In-memory sessions expire when the process stops.

### Five standalone examples

| Sample suffix | What to explore |
| --- | --- |
| [`auth-satoken`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-auth-satoken) · [`auth-shiro`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-auth-shiro) | Explore each session adapter independently of the catalog. |
| [`auth-jwt`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-auth-jwt/README.md) | Validate a bearer token locally and read an order. |
| [`order-outbox`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox) | Compare in-memory and PostgreSQL wiring for storing and retrying events. This example has its own order model. |
| [`mybatis-testcontainers`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis-testcontainers) | Test a user repository and its mapper with MyBatis-Plus and a containerized database. |

The business examples cover Sa-Token, Shiro and native JWT. For remote JWKS, use the separate [OIDC compatibility module](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-auth/ddd4j-javalin-auth-oidc).

<a id="modules"></a>

## Choose Maven modules

These modules share the `io.ddd4j.javalin` group ID. Names below omit the `ddd4j-javalin-` prefix and link to the corresponding POM.

| Modules | Purpose |
| --- | --- |
| [`bom`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-bom/pom.xml) · [`dependencies`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-dependencies/pom.xml) · [`parent`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-parent/pom.xml) | Align adapter versions, third-party libraries and build conventions. |
| [`ddd`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-ddd/pom.xml) · [`core`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-core/pom.xml) | Integrate domain types, Guice bindings, startup and shutdown in reverse order. |
| [`web`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-web/pom.xml) | Register routes and manage request context, error mapping and health checks. |
| [`data`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-data/pom.xml) · [`cache`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-cache/pom.xml) | Wire JPA, MyBatis-Plus, Panache, data access controls and encryption. Bind CacheKit through Guice. |
| [`auth`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-auth/pom.xml) | Combine identity contracts, authentication adapters and license checks. |
| [`mq`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-mq/pom.xml) | Choose a messaging adapter such as Kafka, RabbitMQ, Pulsar, Redis Stream or SQS. |
| [`extensions`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-extensions/pom.xml) | Add PF4J, QLExpress, Excel, QR codes, validation or monitoring. |
| [`testcontainers`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-testcontainers/pom.xml) · [`test-transport`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-test-transport/pom.xml) | Provide test containers and the Docker client transport for tests only. |
| [`samples`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/pom.xml) | Compare shared business logic, persistence bindings and standalone examples. |

<a id="integration"></a>

## Integrate with a Java application

Import the BOM for your branch under `dependencyManagement` and declare the modules you use. This example targets 7.2.x. For 7.1.x or 6.7.x, substitute `7.1.x.20260630-SNAPSHOT` or `6.7.x.20260630-SNAPSHOT`. If the adapter snapshots are unavailable, first run `./mvnw -B -ntp -pl :ddd4j-javalin-bom,:ddd4j-javalin-web -am install` from the matching branch root.

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.ddd4j.javalin</groupId>
      <artifactId>ddd4j-javalin-bom</artifactId>
      <version>7.2.x.20260630-SNAPSHOT</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
  <dependency>
    <groupId>io.ddd4j.javalin</groupId>
    <artifactId>ddd4j-javalin-web</artifactId>
  </dependency>
</dependencies>
```

Register routes with [JavalinConfigCustomizer](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/JavalinConfigCustomizer.java), bind the customizer in Guice and start the server with [Ddd4jJavalinApplication](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java). Compare the two registration snippets below. The [branch guides](#versions) include the imports, configuration and launch commands.

```java
// Javalin 7.1 / 7.2
JavalinConfigCustomizer ping = (config, injector) ->
        config.routes.get("/ping", ctx -> ctx.result("pong"));
```

```java
// Javalin 6.7
JavalinConfigCustomizer ping = (config, injector) ->
        config.router.mount(routes -> routes.get("/ping", ctx -> ctx.result("pong")));
```

Use `/health/liveness` to check process health and `/health/readiness` to decide when to send traffic. Call `app.stop()` during shutdown. Before deployment, review identity and tenant sources, database migrations, shared sessions and idempotency storage with the [release guide](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/RELEASE.md).

<a id="community"></a>

## Documentation, testing and contributions

[Architecture](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/docs/architecture.md) · [Request lifecycle](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/docs/javalin-flow.md) · [Catalog guide](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/README.md) · [Container tests](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/docs/testcontainers-guide.md)

| Branch | Modules | Examples | Data access | Verification | Workflow |
| --- | --- | --- | --- | --- | --- |
| [`feature/7.2.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x) | [Module list](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.en.md#modules) | [Orders](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.en.md#samples) | [Persistence and CQRS](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.en.md#stores) | [Test commands](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.en.md#tests) | [CI](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/.github/workflows/ci.yml) |
| [`feature/7.1.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.1.x) | [Module list](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.en.md#modules) | [Orders](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.en.md#samples) | [Persistence and CQRS](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.en.md#stores) | [Test commands](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.en.md#tests) | [CI](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/.github/workflows/ci.yml) |
| [`feature/6.7.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/6.7.x) | [Module list](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.en.md#modules) | [Orders](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.en.md#samples) | [Persistence and CQRS](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.en.md#stores) | [Test commands](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.en.md#tests) | [CI](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/.github/workflows/ci.yml) |

The project is in **internal beta**. The [CI workflow](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/.github/workflows/ci.yml) checks sessions against Redis and separately verifies sending and receiving with Kafka, RabbitMQ, ActiveMQ, Pulsar, NATS, SQS, Redis Stream, MQTT and RocketMQ. The SQS tests use LocalStack.

When opening an [issue](https://github.com/ddd-4-java/ddd4j-javalin/issues), include the branch, JDK, a minimal reproduction and sanitized results. Target the relevant `feature/*` maintenance branch in your [pull request](https://github.com/ddd-4-java/ddd4j-javalin/pulls) and include regression tests.

### License

[Apache License 2.0](LICENSE)
