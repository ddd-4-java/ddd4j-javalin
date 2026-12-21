<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="DDD4J" width="104"></a>
</p>

<h1 align="center">DDD4J Javalin</h1>

<p align="center">
  <strong>在 Javalin 中用 Guice 装配 DDD4J 的仓储、命令总线和领域事件</strong>
</p>

<p align="center">
  <a href="#versions"><img src="https://img.shields.io/badge/Language-Java-ED8B00" alt="Java"></a>
  <a href="#architecture"><img src="https://img.shields.io/badge/Javalin-1C60D3" alt="Javalin"></a>
  <a href="#build"><img src="https://img.shields.io/badge/Build-Maven-A63232" alt="Maven"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.en.md">English</a> ·
  <a href="#quickstart">快速开始</a> ·
  <a href="#integration">接入项目</a> ·
  <a href="#samples">订单示例</a> ·
  <a href="#architecture">架构</a> ·
  <a href="#configuration">配置</a> ·
  <a href="#modules">模块</a> ·
  <a href="#versions">版本选择</a> ·
  <a href="#build">构建与测试</a> ·
  <a href="#docs">文档</a> ·
  <a href="#contributing">贡献</a>
</p>

**DDD4J Javalin** 把 [DDD4J](https://github.com/ddd-4-java/ddd4j) 的领域模型接入 [Javalin](https://javalin.io/)。下单时，路由接收请求，应用服务在一个事务里读取报价、检查库存并保存订单。[Guice](https://github.com/google/guice) 将仓储接口绑定到不同的持久化实现，同一个订单聚合负责计算金额和确认支付。

<p align="center">
  <img src="assets/ddd4j-javalin-layers.zh-CN.svg" width="100%" alt="Javalin 应用处理路由和事务，Guice 装配适配器，DDD4J 提供聚合、仓储、命令和事件。">
</p>

第一次使用可以从[快速开始](#quickstart)入手。已有项目可直接[接入依赖](#integration)，或查看[订单示例](#samples)。

<a id="quickstart"></a>

## 快速开始 · 注册一条 HTTP 路由

先用 `/ping` 确认 Web 模块可以启动。这个示例只监听本机，无需 Docker 或数据库。准备 Git、Bash 和 curl，按所选分支根 POM 的 `java.version` 选择 JDK，并配置 Maven 以解析 DDD4J 和 Easy4J 快照。

### 1. 获取源码并构建 Web 模块

`master` 提供项目导航。打开[维护分支列表](https://github.com/ddd-4-java/ddd4j-javalin/branches)，选择与应用匹配的 `feature/*` 分支，在提示时输入包含 `feature/` 的完整分支名。已有对应源码时，在仓库根目录直接执行 `./mvnw` 那一步。

```bash
read -r -p 'Javalin branch (feature/...): ' branch
git clone --branch "$branch" --single-branch https://github.com/ddd-4-java/ddd4j-javalin.git
cd ddd4j-javalin
./mvnw -B -ntp -pl :ddd4j-javalin-web -am package dependency:build-classpath \
  -DincludeScope=runtime -Dmdep.outputFile=target/runtime-classpath.txt \
  -DskipTests=false -Dsurefire.skip=false
```

### 2. 创建路由并启动

在仓库根目录运行下面的命令，将 `Ping.java` 写入构建输出目录。下例使用 `config.routes`。如果所选分支使用 `config.router.mount`，请在启动前按下方说明替换注册语句。

<details>
<summary><strong>创建 Ping.java</strong> · 展开完整代码</summary>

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

在 `config.router.mount` 分支，把 `config.routes.get(...)` 一行替换为下面这行。

```java
config.router.mount(routes -> routes.get("/ping", ctx -> ctx.result("pong")));
```

</details>

```bash
web=ddd4j-javalin-web/target
java -cp "$web/classes:$(cat "$web/runtime-classpath.txt")" "$web/Ping.java"
```

在另一个终端请求两个端点。第一个返回 `pong`，第二个返回 `{"status":"LIVE"}`。按 Ctrl+C 停止服务，释放端口后再启动订单示例。

```bash
curl -fsS http://127.0.0.1:7070/ping
curl -fsS http://127.0.0.1:7070/health/liveness
```

<a id="integration"></a>

## 接入已有 Javalin 应用

在 Maven 属性中将 `ddd4j.javalin.version` 设为所选分支根 POM 的 `revision`，再导入 BOM。若适配器尚未发布，先在该分支运行 `./mvnw -B -ntp -pl :ddd4j-javalin-bom,:ddd4j-javalin-web -am install`。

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

通过 `JavalinConfigCustomizer` 注册路由，在处理器中使用同一个 Guice 注入器取得应用服务。将模块和扫描包交给 `Ddd4jJavalinApplication.run(...)`，退出时调用返回实例的 `stop()`。完整装配见[快速开始](#quickstart)。

<a id="samples"></a>

## 订单示例 · 改价、限量与支付重试

商品改价后，已下单的顾客该付多少钱？[订单示例](#orders)用一次下单和两次改价展示成交价快照、库存占用和支付重试。切换到 JPA、MyBatis、MyBatis-Plus、Panache 或 R2DBC，可以用同一组请求核对结果。

### 启动本地交易服务

在所选维护分支的根目录运行。除快速开始的工具外，还需要 Docker 和 OpenSSL。

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-sample-basic -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh basic 7070
```

`basic` 使用 MyBatis-Plus。[启动脚本](ddd4j-javalin-samples/run-local.sh) 创建独立的 MySQL 容器，生成随机口令并将数据库端口绑定到本机。保持此终端运行。结束时按 Ctrl+C，脚本会清理临时容器及其数据。

> 普通模式和 CQRS 模式信任本机的 `X-Tenant-Id` 请求头，示例会自动建表。仅在本地演示环境使用这些设置。

<a id="orders"></a>

### 1. 创建商品，分页查询，下单

等服务启动后，在第二个 Bash 终端按顺序执行本节命令。金额单位为分。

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

就绪端点返回 `READY`，商品和订单创建均返回 `201`。第一页显示 `total=1`。两份午餐每份 1250 分，订单 `T1` 的 `grossAmountCent` 为 2500，状态为 `AWAITING_PAYMENT`。

### 2. 批量改价，验证回滚和限量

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

| 操作 | 预期结果 |
| --- | --- |
| 把 `S1` 与不存在的 `MISSING` 一起改价 | 返回 `404`。重新读取 `G1`，`S1` 仍为 1250 分。 |
| 同时更新 `S1` 和 `S2` | 新报价为 1600 和 800 分。`T1` 明细的 `unitPriceCent` 仍为 1250。 |
| 将 `S1` 限量设为 2，再创建 `T2` | `T1` 已占用两份。库存显示 `occupied=2`、`available=0`，第二次下单返回 `409`。 |

### 3. 重试支付，履约，检查租户隔离

```bash
pay="$api/orders/T1/payment"
for attempt in 1 2; do
  curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' -d '{"paidAmountCent":2500}' "$pay"
done
curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' -d '{"paidAmountCent":2501}' "$pay"
curl -siS -X POST -H "$tenant" "$api/orders/T1/fulfill"
curl -siS -H 'X-Tenant-Id: south' "$api/orders/T1"
```

两次等额支付都返回 `200` 和 `CONFIRMED`。复用同一个键却修改金额，服务返回 `409`。履约后 `fulfillmentState` 为 `FULFILLED`。另一个租户读取 `T1` 得到 `404`。再次演练时，请换租户或重启临时库。

<a id="stores"></a>

### 切换持久化实现

在第一个终端按 Ctrl+C，回到仓库根目录。将 `store` 设为下表任一入口。每个运行包只装配一种交易仓储，启动后可重放[订单请求](#orders)。

```bash
store=jpa
./mvnw -B -ntp -pl ":ddd4j-javalin-sample-$store" -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh "$store" 7070
```

| `store` | 交易会话 | 实现要点 |
| --- | --- | --- |
| [`jpa`](ddd4j-javalin-samples/ddd4j-javalin-sample-jpa) | [JpaTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-jpa/src/main/java/io/ddd4j/javalin/sample/infrastructure/jpa/JpaTradeSession.java) | 实体映射、悲观锁与事务回滚 |
| [`mybatis`](ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis) | [MybatisTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatis/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatis/MybatisTradeSession.java) | 用同一 SQL 会话写入订单主表与明细 |
| [`mybatisplus`](ddd4j-javalin-samples/ddd4j-javalin-sample-mybatisplus) | [MybatisPlusTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatisplus/MybatisPlusTradeSession.java) | 按租户加载聚合，保存变更的 SKU |
| [`panache`](ddd4j-javalin-samples/ddd4j-javalin-sample-panache) | [PanacheTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-panache/src/main/java/io/ddd4j/javalin/sample/infrastructure/panache/PanacheTradeSession.java) | 由 Quarkus 增强实体，CDI 和 JTA 管理持久化，Javalin 处理 HTTP |
| [`r2dbc`](ddd4j-javalin-samples/ddd4j-javalin-sample-r2dbc) | [R2dbcTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/javalin/sample/infrastructure/r2dbc/R2dbcTradeSession.java) | 按订阅开启事务，在取消时回滚并释放行锁 |

### 九个交易入口

[`basic`](ddd4j-javalin-samples/ddd4j-javalin-sample-basic)、[`cqrs`](ddd4j-javalin-samples/ddd4j-javalin-sample-cqrs)、[`satoken`](ddd4j-javalin-samples/ddd4j-javalin-sample-satoken) 和 [`shiro`](ddd4j-javalin-samples/ddd4j-javalin-sample-shiro) 默认使用 MyBatis-Plus。其余五个入口见[持久化表](#stores)。要运行前四种模式中的任意一种，把[切换持久化](#stores)命令中的 `store` 设为相应入口名。

**观察 CQRS 的读写时差。** 设 `store=cqrs` 并重新打包、启动。在新库上只重复[第 1 步](#orders)。创建 `T1` 返回 `201`，紧接着查询返回 `404`，此时读模型还没有这笔订单。在请求终端重建投影后再查询。

```bash
curl -siS -X POST -H "$tenant" "$api/projections/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

查询现在返回 `200` 和 `AWAITING_PAYMENT`。支付后需再次重建投影才能读到 `CONFIRMED`。

<a id="architecture"></a>

## Guice 如何装配订单仓储

先看一次下单如何从 HTTP 路由进入事务，再沿仓储接口找到上表中的交易会话。Guice 在应用启动时装配服务。请求进入后，当前交易会话负责提交或回滚，领域对象维护业务状态。

| 模块后缀 | 入口 | 职责 |
| --- | --- | --- |
| `sample-bootstrap` | [CatalogApplication](ddd4j-javalin-samples/ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java) | 选择仓储、认证方式和路由。 |
| `sample-adapter-http` | [JavalinCatalogRoutes](ddd4j-javalin-samples/ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/javalin/JavalinCatalogRoutes.java) | 读取租户、路径参数和请求体，把结果转为 HTTP 响应。 |
| `sample-app` | [CatalogService](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java) | 在同一事务内取得报价、检查数量并保存订单。 |
| `sample-domain` | [GoodsSpu](ddd4j-javalin-samples/ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java) | 维护规格、单价与可售上限。 |
| `sample-app` | [CatalogOrderView](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/projection/CatalogOrderView.java) | 从订单快照生成可重建的查询投影。 |

`sample-client` 定义请求和响应契约，`sample-infrastructure-common` 提供共用的数据库支持，`sample-testkit` 复用测试场景。它们和上面的四个业务模块、五个持久化实现一起，构成 12 个共享模块。

<a id="configuration"></a>

## 应用配置与身份认证

使用 `run(args, basePackages, ...)` 时，`Ddd4jJavalinPropertiesLoader` 依次读取类路径上的 `application.properties`、环境变量、JVM 系统属性和命令行端口，后者优先。快速开始使用显式配置对象，也可在启动参数末尾加 `--port 7071` 切换端口。

```properties
ddd4j.web.javalin.host=127.0.0.1
ddd4j.web.javalin.port=7070
ddd4j.web.javalin.health-endpoint=true
```

`/health/liveness` 检查进程存活，`/health/readiness` 返回 `200` 或 `503`，供流量入口判断服务是否就绪。交易示例还会检查数据库。上线前请核对可信租户来源、数据库迁移、共享会话和幂等存储。

**切换到会话鉴权。** 用 `satoken` 或 `shiro` 启动时，按提示为 `writer` 和 `reader` 设置两个不同的临时口令。按[交易指南](ddd4j-javalin-samples/README.md)登录。租户来自登录主体。Sa-Token 示例演示退出撤销，Shiro 示例演示请求结束时恢复线程主体。内存会话随进程退出而失效。

业务示例提供 Sa-Token、Shiro 和原生 JWT 三种鉴权方式。需要通过远程 JWKS 验签时，可单独接入 [OIDC 兼容模块](ddd4j-javalin-auth/ddd4j-javalin-auth-oidc)。

<a id="modules"></a>

## Maven 模块

以下模块使用 `io.ddd4j.javalin` 组名。表中省略 `ddd4j-javalin-` 前缀，具体清单以所选分支的 POM 为准。

| 模块 | 用途 |
| --- | --- |
| [`bom`](ddd4j-javalin-bom/pom.xml) · [`dependencies`](ddd4j-javalin-dependencies/pom.xml) · [`parent`](ddd4j-javalin-parent/pom.xml) | 统一适配器版本、第三方依赖版本和构建约定。 |
| [`ddd`](ddd4j-javalin-ddd/pom.xml) · [`core`](ddd4j-javalin-core/pom.xml) | 接入领域类型、Guice 绑定、启动与逆序关闭。 |
| [`web`](ddd4j-javalin-web/pom.xml) | 注册路由，管理请求上下文、异常转换和健康检查。 |
| [`data`](ddd4j-javalin-data/pom.xml) · [`cache`](ddd4j-javalin-cache/pom.xml) | 接入 JPA、MyBatis-Plus、Panache、数据权限和加密。通过 Guice 装配 CacheKit。 |
| [`auth`](ddd4j-javalin-auth/pom.xml) | 按需组合身份接口、认证适配器与许可证校验。 |
| [`mq`](ddd4j-javalin-mq/pom.xml) | 接入消息客户端。按业务选择 Kafka、RabbitMQ、Pulsar、Redis Stream、SQS 等。 |
| [`extensions`](ddd4j-javalin-extensions/pom.xml) | 接入 PF4J、QLExpress、Excel、二维码、校验和监控。 |
| [`testcontainers`](ddd4j-javalin-testcontainers/pom.xml) · [`test-transport`](ddd4j-javalin-test-transport/pom.xml) | 提供测试容器和 Docker 客户端传输层，仅供测试使用。 |
| [`samples`](ddd4j-javalin-samples/pom.xml) | 对照共享业务模块、不同存储和独立示例的装配。 |

三条线的 [Maven 示例清单](ddd4j-javalin-samples/pom.xml) 都包含 26 个子模块。除了 12 个共享模块，还有 9 个可用 `run-local.sh` 启动的交易应用和 5 个独立示例。

### 五个独立示例

| 示例后缀 | 适合研究的问题 |
| --- | --- |
| [`auth-satoken`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-satoken) · [`auth-shiro`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-shiro) | 分别查看两个鉴权适配器的独立接入方式。 |
| [`auth-jwt`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-jwt/README.md) | 本地校验 Bearer 令牌，访问订单读取接口。 |
| [`order-outbox`](ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox) | 对比内存与 PostgreSQL 装配，跟踪订单事件的保存和重发。这套订单模型独立于商品交易示例。 |
| [`mybatis-testcontainers`](ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis-testcontainers) | 用 MyBatis-Plus 和容器数据库验证用户仓储与 Mapper 的配合。 |

<a id="versions"></a>

## 版本选择与兼容性

在[维护分支](https://github.com/ddd-4-java/ddd4j-javalin/branches)中先匹配现有应用的 JDK、Javalin 和持久化 API，再选择对应的 DDD4J 和适配器。

| 需要确认的兼容点 | 从哪里核对 |
| --- | --- |
| JDK、DDD4J 和适配器 | 根 `pom.xml` 的 `java.version`、`ddd4j.version`、`revision`。使用该分支的 `./mvnw`。 |
| 路由与 HTTP 容器 | 对照 `JavalinCatalogRoutes` 的 `config.routes` 或 `config.router.mount` 写法，使用依赖管理中匹配的 Javalin、Jetty 和 Guice。 |
| JPA 与 Panache | 核对 `JpaTradeSession` 的 `javax.persistence` 或 `jakarta.persistence` 导入，保持实体、事务提供者和增强插件一致。 |

仍在使用旧版 Jetty 的应用，部署前请对照[安全公告](https://jetty.org/security.html)核实实际启用的 HTTP 和 WebSocket 组件及可用修复。

<a id="tests"></a>

<a id="build"></a>

## 构建与测试

在维护分支根目录准备 Docker、Python 3 和独立 Redis。将 `TEST_REDIS_PORT` 设为本机测试实例的端口。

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

项目当前处于 **内部 Beta** 阶段。[持续集成](.github/workflows/ci.yml) 使用真实 Redis 检查会话，并分别检查 Kafka、RabbitMQ、ActiveMQ、Pulsar、NATS、SQS、Redis Stream、MQTT 和 RocketMQ 的收发。SQS 使用 LocalStack。

<a id="community"></a>

<a id="docs"></a>

## 文档与社区

[架构](docs/architecture.md) · [请求生命周期](docs/javalin-flow.md) · [交易指南](ddd4j-javalin-samples/README.md) · [容器测试](docs/testcontainers-guide.md)

<a id="contributing"></a>

### 参与贡献

欢迎在 [Issues](https://github.com/ddd-4-java/ddd4j-javalin/issues) 中附上分支、JDK、最小复现命令和脱敏后的结果。提交 [Pull Request](https://github.com/ddd-4-java/ddd4j-javalin/pulls) 时请选择对应的 `feature/*` 维护分支，并附上相关回归测试。

### 许可证

[Apache License 2.0](LICENSE)
