<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="DDD4J" width="104"></a>
</p>

<h1 align="center">DDD4J Javalin</h1>

<p align="center">
  <strong>Wire DDD4J repositories, the command bus and domain events in Javalin with Guice.</strong>
</p>

<p align="center">
  <a href="#versions"><img src="https://img.shields.io/badge/Language-Java-ED8B00" alt="Java"></a>
  <a href="#architecture"><img src="https://img.shields.io/badge/Javalin-1C60D3" alt="Javalin"></a>
  <a href="#build"><img src="https://img.shields.io/badge/Build-Maven-A63232" alt="Maven"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="#integration">Integration</a> ·
  <a href="#samples">Orders</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#configuration">Configuration</a> ·
  <a href="#modules">Modules</a> ·
  <a href="#versions">Compatibility</a> ·
  <a href="#build">Build and test</a> ·
  <a href="#docs">Docs</a> ·
  <a href="#contributing">Contributing</a>
</p>

**DDD4J Javalin** connects [DDD4J](https://github.com/ddd-4-java/ddd4j) domain models to [Javalin](https://javalin.io/). When a customer places an order, a route receives the request and an application service reads the quote, checks stock and saves the order in one transaction. [Guice](https://github.com/google/guice) binds the repository to the chosen store. The same order aggregate handles pricing and payment across stores.

<p align="center">
  <img src="assets/ddd4j-javalin-layers.svg" width="100%" alt="Javalin handles routes and transactions. Guice wires adapters to DDD4J aggregates, repositories, commands and events.">
</p>

Start with the [quickstart](#quickstart), [add the dependencies](#integration) to an existing application or explore the [order examples](#samples).

<a id="quickstart"></a>

## Quickstart · Register an HTTP route

Use `/ping` to check that the web module starts. This loopback example needs no Docker or database. Prepare Git, Bash and curl. Use the JDK specified by `java.version` in your branch’s root POM and configure Maven to resolve DDD4J and Easy4J snapshots.

### 1. Get the source and build the web module

Use `master` as the project overview. Choose a `feature/*` line from the [branch list](https://github.com/ddd-4-java/ddd4j-javalin/branches) and enter its full name, including `feature/`, at the prompt. If you already have that checkout, start with the `./mvnw` command at its root.

```bash
read -r -p 'Javalin branch (feature/...): ' branch
git clone --branch "$branch" --single-branch https://github.com/ddd-4-java/ddd4j-javalin.git
cd ddd4j-javalin
./mvnw -B -ntp -pl :ddd4j-javalin-web -am package dependency:build-classpath \
  -DincludeScope=runtime -Dmdep.outputFile=target/runtime-classpath.txt \
  -DskipTests=false -Dsurefire.skip=false
```

### 2. Create the route and start the server

Run the following commands from the repository root to write `Ping.java` to the build output directory. The example uses `config.routes`. If your branch uses `config.router.mount`, replace the registration line as shown below before starting the server.

<details>
<summary><strong>Create Ping.java</strong> · Show the complete example</summary>

```bash
web=ddd4j-javalin-web/target
cat > "$web/Ping.java" <<'JAVA'
package example;

import com.google.inject.Module;
import com.google.inject.multibindings.Multibinder;
import io.ddd4j.javalin.web.Ddd4jJavalinApplication;
import io.ddd4j.javalin.web.Ddd4jJavalinProperties;
import io.ddd4j.javalin.web.JavalinConfigCustomizer;

public final class Ping {
    public static void main(String[] args) {
        Ddd4jJavalinProperties web = new Ddd4jJavalinProperties();
        web.setHost("127.0.0.1");
        web.setPort(7070);
        web.setPublicPaths(new String[] {"/ping", "/health", "/health/liveness", "/health/readiness"});

        JavalinConfigCustomizer ping = (config, injector) ->
                config.routes.get("/ping", ctx -> ctx.result("pong"));
        Module routes = binder -> Multibinder.newSetBinder(binder, JavalinConfigCustomizer.class)
                .addBinding().toInstance(ping);
        Ddd4jJavalinApplication.run(web, args, "example", routes);
    }
}
JAVA
```

For branches using `config.router.mount`, replace the `config.routes.get(...)` line with this one.

```java
config.router.mount(routes -> routes.get("/ping", ctx -> ctx.result("pong")));
```

</details>

```bash
web=ddd4j-javalin-web/target
java -cp "$web/classes:$(cat "$web/runtime-classpath.txt")" "$web/Ping.java"
```

In a second terminal, request both endpoints. The first returns `pong`, the second `{"status":"LIVE"}`. Stop the server with Ctrl+C to free the port before starting the order example.

```bash
curl -fsS http://127.0.0.1:7070/ping
curl -fsS http://127.0.0.1:7070/health/liveness
```

<a id="integration"></a>

## Add DDD4J to an existing Javalin application

Set the Maven property `ddd4j.javalin.version` to the `revision` in your branch’s root POM, then import the BOM. If the adapters are unpublished, first run `./mvnw -B -ntp -pl :ddd4j-javalin-bom,:ddd4j-javalin-web -am install` on that branch.

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.ddd4j.javalin</groupId>
      <artifactId>ddd4j-javalin-bom</artifactId>
      <version>${ddd4j.javalin.version}</version>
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

Register routes through `JavalinConfigCustomizer` and resolve application services from the same Guice injector. Pass the modules and scan package to `Ddd4jJavalinApplication.run(...)`. Call `stop()` on the returned instance at shutdown. See the [quickstart](#quickstart) for the wiring.

<a id="samples"></a>

## Order examples · Price changes, stock limits and payment retries

What happens to an existing order when the catalog price changes? [Place an order](#orders) and try two price updates to see how price snapshots, reserved stock and payment retries work. Replay the same requests with JPA, MyBatis, MyBatis-Plus, Panache or R2DBC.

### Start the catalog service

Run from the root of your maintenance branch. In addition to the quickstart tools, you need Docker and OpenSSL.

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-sample-basic -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh basic 7070
```

`basic` uses MyBatis-Plus. The [launcher](ddd4j-javalin-samples/run-local.sh) starts a dedicated MySQL container with random passwords and publishes its database port on loopback. Keep this terminal open. Press Ctrl+C when finished to remove the temporary container and its data.

> The plain and CQRS demos trust the local `X-Tenant-Id` header and create tables automatically. Keep these settings confined to a local demo environment.

<a id="orders"></a>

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

### Switch persistence implementations

Press Ctrl+C in the first terminal and return to the repository root. Set `store` to any entry below. Each application packages one catalog repository implementation. Replay the [order requests](#orders) after startup.

```bash
store=jpa
./mvnw -B -ntp -pl ":ddd4j-javalin-sample-$store" -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh "$store" 7070
```

| `store` | Trade session | What to look for |
| --- | --- | --- |
| [`jpa`](ddd4j-javalin-samples/ddd4j-javalin-sample-jpa) | [JpaTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-jpa/src/main/java/io/ddd4j/javalin/sample/infrastructure/jpa/JpaTradeSession.java) | Entity mapping, pessimistic locks and rollback |
| [`mybatis`](ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis) | [MybatisTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatis/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatis/MybatisTradeSession.java) | Write an order and its lines in one SQL session |
| [`mybatisplus`](ddd4j-javalin-samples/ddd4j-javalin-sample-mybatisplus) | [MybatisPlusTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatisplus/MybatisPlusTradeSession.java) | Load tenant-scoped aggregates and persist changed SKUs |
| [`panache`](ddd4j-javalin-samples/ddd4j-javalin-sample-panache) | [PanacheTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-panache/src/main/java/io/ddd4j/javalin/sample/infrastructure/panache/PanacheTradeSession.java) | Use Quarkus enhancement, CDI and JTA for persistence while Javalin serves HTTP |
| [`r2dbc`](ddd4j-javalin-samples/ddd4j-javalin-sample-r2dbc) | [R2dbcTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/javalin/sample/infrastructure/r2dbc/R2dbcTradeSession.java) | Start a transaction per subscription and release locks on cancellation |

### Nine catalog applications

[`basic`](ddd4j-javalin-samples/ddd4j-javalin-sample-basic), [`cqrs`](ddd4j-javalin-samples/ddd4j-javalin-sample-cqrs), [`satoken`](ddd4j-javalin-samples/ddd4j-javalin-sample-satoken) and [`shiro`](ddd4j-javalin-samples/ddd4j-javalin-sample-shiro) default to MyBatis-Plus. The other five entries are in the [persistence table](#stores). To try one of the first four, set `store` to its entry name in the [build and launch commands](#stores).

**Observe CQRS read lag.** Set `store=cqrs`, rebuild and start the app. On the fresh database repeat only [step 1](#orders). Creating `T1` returns `201`. The immediate read returns `404` because the projection has no entry yet. In the request terminal, rebuild the projection and read it again.

```bash
curl -siS -X POST -H "$tenant" "$api/projections/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

The query now returns `200` and `AWAITING_PAYMENT`. Rebuild again after payment to see `CONFIRMED` in the read model.

<a id="architecture"></a>

## How Guice wires order repositories

Trace an order from its HTTP route into the transaction, then follow the repository interface to a trade session above. Guice wires services at startup. During the request, the active trade session handles commit or rollback while the domain object holds business state.

| Module suffix | Entry point | Responsibility |
| --- | --- | --- |
| `sample-bootstrap` | [CatalogApplication](ddd4j-javalin-samples/ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java) | Selects repositories, authentication and routes. |
| `sample-adapter-http` | [JavalinCatalogRoutes](ddd4j-javalin-samples/ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/javalin/JavalinCatalogRoutes.java) | Reads the tenant, path and body, then maps the result to HTTP. |
| `sample-app` | [CatalogService](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java) | Reads a quote, checks quantity and saves the order in one transaction. |
| `sample-domain` | [GoodsSpu](ddd4j-javalin-samples/ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java) | Owns SKUs, prices and stock limits. |
| `sample-app` | [CatalogOrderView](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/projection/CatalogOrderView.java) | Builds a replaceable read projection from the order snapshot. |

The other shared modules are `sample-client` for request and response contracts, `sample-infrastructure-common` for database support and `sample-testkit` for reusable test scenarios. Together with the four application modules above and five persistence implementations, they make up 12 shared modules.

<a id="configuration"></a>

## Application configuration and authentication

With `run(args, basePackages, ...)`, `Ddd4jJavalinPropertiesLoader` reads classpath `application.properties`, environment variables, JVM system properties and the command-line port in increasing order of precedence. The quickstart supplies a configuration object explicitly. Append `--port 7071` to override its port.

```properties
ddd4j.web.javalin.host=127.0.0.1
ddd4j.web.javalin.port=7070
ddd4j.web.javalin.health-endpoint=true
```

Use `/health/liveness` for process health and `/health/readiness` for routing decisions. Readiness returns `200` or `503`. The catalog also checks database access. Review trusted tenant sources, database migrations, shared sessions and idempotency storage before deployment.

**Switch to session authentication.** When starting `satoken` or `shiro`, enter different temporary passwords for `writer` and `reader`. Follow the [catalog guide](ddd4j-javalin-samples/README.md) to sign in. The principal supplies the tenant. Sa-Token demonstrates logout revocation. Shiro restores the previous thread subject after each request. In-memory sessions expire when the process stops.

The business examples cover Sa-Token, Shiro and native JWT. For remote JWKS, use the separate [OIDC compatibility module](ddd4j-javalin-auth/ddd4j-javalin-auth-oidc).

<a id="modules"></a>

## Maven modules

Modules use group ID `io.ddd4j.javalin`. The table omits the `ddd4j-javalin-` prefix. See the POM on your branch for the full list.

| Modules | Purpose |
| --- | --- |
| [`bom`](ddd4j-javalin-bom/pom.xml) · [`dependencies`](ddd4j-javalin-dependencies/pom.xml) · [`parent`](ddd4j-javalin-parent/pom.xml) | Align adapter versions, third-party libraries and build conventions. |
| [`ddd`](ddd4j-javalin-ddd/pom.xml) · [`core`](ddd4j-javalin-core/pom.xml) | Integrate domain types, Guice bindings, startup and shutdown in reverse order. |
| [`web`](ddd4j-javalin-web/pom.xml) | Register routes and manage request context, error mapping and health checks. |
| [`data`](ddd4j-javalin-data/pom.xml) · [`cache`](ddd4j-javalin-cache/pom.xml) | Wire JPA, MyBatis-Plus, Panache, data access controls and encryption. Bind CacheKit through Guice. |
| [`auth`](ddd4j-javalin-auth/pom.xml) | Combine identity contracts, authentication adapters and license checks. |
| [`mq`](ddd4j-javalin-mq/pom.xml) | Choose a messaging adapter such as Kafka, RabbitMQ, Pulsar, Redis Stream or SQS. |
| [`extensions`](ddd4j-javalin-extensions/pom.xml) | Add PF4J, QLExpress, Excel, QR codes, validation or monitoring. |
| [`testcontainers`](ddd4j-javalin-testcontainers/pom.xml) · [`test-transport`](ddd4j-javalin-test-transport/pom.xml) | Provide test containers and the Docker client transport for tests only. |
| [`samples`](ddd4j-javalin-samples/pom.xml) | Compare shared business logic, persistence bindings and standalone examples. |

The [Maven sample list](ddd4j-javalin-samples/pom.xml) has 26 modules on each branch. Alongside the 12 shared modules are nine catalog applications supported by `run-local.sh` and five standalone examples.

### Five standalone examples

| Sample suffix | What to explore |
| --- | --- |
| [`auth-satoken`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-satoken) · [`auth-shiro`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-shiro) | Explore each session adapter independently of the catalog. |
| [`auth-jwt`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-jwt/README.md) | Validate a bearer token locally and read an order. |
| [`order-outbox`](ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox) | Compare in-memory and PostgreSQL wiring for storing and retrying events. This example has its own order model. |
| [`mybatis-testcontainers`](ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis-testcontainers) | Test a user repository and its mapper with MyBatis-Plus and a containerized database. |

<a id="versions"></a>

## Version selection and compatibility

Choose a [maintenance branch](https://github.com/ddd-4-java/ddd4j-javalin/branches) that matches your JDK, Javalin and persistence APIs. Then select the corresponding DDD4J and adapter versions.

| Compatibility check | Where to look |
| --- | --- |
| JDK, DDD4J and adapters | Read `java.version`, `ddd4j.version` and `revision` in the root `pom.xml`. Use that branch’s `./mvnw`. |
| Routing and HTTP server | Check whether `JavalinCatalogRoutes` uses `config.routes` or `config.router.mount`. Keep Javalin, Jetty and Guice aligned with dependency management. |
| JPA and Panache | Check the `javax.persistence` or `jakarta.persistence` imports in `JpaTradeSession`. Align entities, transaction providers and enhancement plugins. |

For older Jetty installations, check the [security advisories](https://jetty.org/security.html) against enabled HTTP and WebSocket components and available fixes before deployment.

<a id="tests"></a>

<a id="build"></a>

## Build and test

Run from a maintenance branch with Docker, Python 3 and a dedicated Redis instance. Set `TEST_REDIS_PORT` to the local test port.

```bash
python3 -B -m unittest discover -s scripts -p 'test_*.py'
python3 scripts/check_no_records.py
./mvnw -B -ntp clean verify -Pjavalin-integration-tests \
  -DskipTests=false -Dsurefire.skip=false -DskipITs=false \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
python3 scripts/verify_satoken_redis.py
python3 scripts/verify_mq_it.py
python3 scripts/verify-catalog-samples.py --reports
```

The project is in **internal beta**. The [CI workflow](.github/workflows/ci.yml) checks sessions against Redis and separately verifies sending and receiving with Kafka, RabbitMQ, ActiveMQ, Pulsar, NATS, SQS, Redis Stream, MQTT and RocketMQ. The SQS tests use LocalStack.

<a id="community"></a>

<a id="docs"></a>

## Documentation and community

[Architecture](docs/architecture.md) · [Request lifecycle](docs/javalin-flow.md) · [Catalog guide](ddd4j-javalin-samples/README.md) · [Container tests](docs/testcontainers-guide.md)

<a id="contributing"></a>

### Contributing

When opening an [issue](https://github.com/ddd-4-java/ddd4j-javalin/issues), include the branch, JDK, a minimal reproduction and sanitized results. Target the relevant `feature/*` maintenance branch in your [pull request](https://github.com/ddd-4-java/ddd4j-javalin/pulls) and include regression tests.

### License

[Apache License 2.0](LICENSE)
