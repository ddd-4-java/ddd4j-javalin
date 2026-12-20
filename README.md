<h1 align="center">DDD4J Javalin</h1>

<p align="center">
  <strong>用 Javalin 定义路由，用 Guice 装配仓储、命令总线和领域事件</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-17-ED8B00" alt="Java 17"></a>
  <a href="ddd4j-javalin-dependencies/pom.xml"><img src="https://img.shields.io/badge/Javalin-6.7.0-1C60D3" alt="Javalin 6.7.0"></a>
  <a href="https://github.com/ddd-4-java/ddd4j-javalin/actions/workflows/ci.yml?query=branch%3Afeature%2F6.7.x"><img src="https://github.com/ddd-4-java/ddd4j-javalin/actions/workflows/ci.yml/badge.svg?branch=feature%2F6.7.x" alt="GitHub CI feature/6.7.x"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.en.md">English</a> ·
  <a href="#quickstart">快速开始</a> ·
  <a href="#integration">接入</a> ·
  <a href="#samples">订单示例</a> ·
  <a href="#stores">持久化</a> ·
  <a href="#architecture">架构</a> ·
  <a href="#configuration">配置</a> ·
  <a href="#modules">模块</a> ·
  <a href="#versions">版本</a> ·
  <a href="#tests">测试</a> ·
  <a href="#docs">文档</a>
</p>

**DDD4J Javalin** 把 [DDD4J](https://github.com/ddd-4-java/ddd4j) 的领域模型接入 [Javalin](https://javalin.io/)。你用 Java 声明路由，[Guice](https://github.com/google/guice) 负责注入应用服务。订单示例展示了如何在同一个事务里读取报价、检查可售数量并保存订单。换用另一种仓储时，客户端仍然发送相同的请求。

<p align="center">
  <img src="assets/ddd4j-javalin-layers.zh-CN.svg" width="100%" alt="Javalin 应用定义路由和事务，DDD4J Javalin 通过 Guice 装配适配器，DDD4J 提供领域接口。">
</p>

**当前分支** · `feature/6.7.x` · JDK 17 · Javalin 6.7.0 · DDD4J 1.0.x · [其他版本](#versions)

只想看业务流程，可以直接[运行订单示例](#samples)。使用 Spring 容器的项目可参阅 [DDD4J Boot](https://github.com/ddd-4-java/ddd4j-boot)。

<a id="quickstart"></a>

## 快速开始 · 注册一条路由

用 JDK 17 和仓库自带的 Maven 3.9.16 Wrapper 启动一个只监听本机的服务。这个示例无需数据库。Maven 须能解析 DDD4J `1.0.x.20260630-SNAPSHOT` 和对应的 Easy4J 依赖。若私服返回 401，先检查本机 Maven 配置。

在本分支根目录安装 Web 模块和版本清单。下文使用 Bash 和一个新的同级目录 `ping-demo`。

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-bom,:ddd4j-javalin-web -am install
mkdir -p ../ping-demo/src/main/java/example
```

将以下内容保存到 `../ping-demo/pom.xml`。

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>example</groupId>
  <artifactId>ping</artifactId>
  <version>1.0.0</version>
  <properties>
    <maven.compiler.release>17</maven.compiler.release>
  </properties>
  <dependencies>
    <dependency>
      <groupId>io.ddd4j.javalin</groupId>
      <artifactId>ddd4j-javalin-web</artifactId>
      <version>6.7.x.20260630-SNAPSHOT</version>
    </dependency>
  </dependencies>
</project>
```

将以下内容保存到 `../ping-demo/src/main/java/example/Ping.java`。Javalin 6 通过 `config.router.mount` 注册路由。

```java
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
                config.router.mount(routes -> routes.get("/ping", ctx -> ctx.result("pong")));
        Module routes = binder -> Multibinder.newSetBinder(binder, JavalinConfigCustomizer.class)
                .addBinding().toInstance(ping);
        Ddd4jJavalinApplication.run(web, args, "example", routes);
    }
}
```

在仓库根目录运行。下列命令将编译结果和依赖路径保存在示例项目中。

```bash
./mvnw -B -ntp -f ../ping-demo/pom.xml compile dependency:build-classpath -Dmdep.outputFile=cp
java -cp "../ping-demo/target/classes:$(cat ../ping-demo/cp)" example.Ping
```

在另一个终端请求两个公开端点。前者返回 `pong`，后者返回 `{"status":"LIVE"}`。两个响应的状态码都是 200。按 Ctrl+C 停止服务，释放 7070 端口。

```bash
curl -fsS http://127.0.0.1:7070/ping
curl -fsS http://127.0.0.1:7070/health/liveness
```

<a id="integration"></a>

## 接入已有应用

在已有 Maven 应用里添加 `io.ddd4j.javalin:ddd4j-javalin-web:6.7.x.20260630-SNAPSHOT`。接入多个模块时，可以在 `dependencyManagement` 中以 `pom` 和 `import` 导入同版本的 [ddd4j-javalin-bom](ddd4j-javalin-bom/pom.xml)，再按需声明依赖。

1. 用 [JavalinConfigCustomizer](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/JavalinConfigCustomizer.java) 注册处理器。将应用服务绑定到同一个 Guice 注入器，通过 `injector.getInstance(...)` 获取实例。
2. 调用 [Ddd4jJavalinApplication](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java) 的 `run` 方法，传入扫描包和应用模块。返回的 Javalin 实例已启动。应用负责事务边界，`app.stop()` 会关闭运行时。
3. 参考 [Ddd4jJavalinApplicationTest](ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/Ddd4jJavalinApplicationTest.java)，在随机端口启动服务，用 HTTP 请求验证路由和响应。

<a id="samples"></a>

## 订单示例 · 改价、库存和支付重试

从仓库根目录运行。需要本地 Docker、OpenSSL 和 curl。`basic` 使用 MyBatis-Plus。[启动脚本](ddd4j-javalin-samples/run-local.sh) 创建独立的 `mysql:8.0.36` 容器，生成随机口令，并把数据库端口绑定到本机。按 Ctrl+C 后脚本会移除容器及数据。

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-sample-basic -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh basic 7070
```

### 为两份午餐下单

等应用启动后，在第二个 Bash 终端依次执行本节所有命令。普通模式和 CQRS 模式信任本机请求头 `X-Tenant-Id`。仅将此设置用于演示。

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

就绪检查返回 `READY`。创建商品和订单各返回 201。分页响应的 `total` 为 1。订单 `T1` 的状态为 `AWAITING_PAYMENT`，两份商品每份 1250 分，`grossAmountCent` 为 2500。

### 验证整批回滚和可售上限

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

1. 第一次改价包含不存在的规格，返回 404。读回 `G1`，确认 `S1` 仍为 1250 分。
2. 第二次改价成功。新报价为 1600 和 800 分，`T1` 保留原成交单价 1250 分。
3. `S1` 的可售上限设为 2，`T1` 已占用两份。库存查询返回 `occupied=2`、`available=0`。创建 `T2` 返回 409。

### 重试支付并履约

```bash
pay="$api/orders/T1/payment"
for attempt in 1 2; do
  curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' \
    -d '{"paidAmountCent":2500}' "$pay"
done
curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' \
  -d '{"paidAmountCent":2501}' "$pay"
curl -siS -X POST -H "$tenant" "$api/orders/T1/fulfill"
curl -siS -H 'X-Tenant-Id: south' "$api/orders/T1"
```

同一支付键和金额提交两次均返回 200 和 `CONFIRMED`。把金额改为 2501，服务返回 409。履约后 `fulfillmentState` 为 `FULFILLED`。另一个租户查询 `T1` 得到 404。重跑示例时请使用新租户或重启临时库。

<a id="stores"></a>

## 切换持久化与查询模式

停止当前实例。每次选一种存储，重新打包后用同一组请求验证。`basic`、`cqrs`、`satoken` 和 `shiro` 默认使用 MyBatis-Plus。下表五个独立入口各自只装配一种交易仓储。

```bash
store=jpa
./mvnw -B -ntp -pl ":ddd4j-javalin-sample-$store" -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh "$store" 7070
```

| `store` | 交易会话 | 跟读重点 |
| --- | --- | --- |
| `mybatis` | [MybatisTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatis/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatis/MybatisTradeSession.java) | 主表和明细共享一个 SQL 会话 |
| `mybatisplus` | [MybatisPlusTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatisplus/MybatisPlusTradeSession.java) | 按租户查找聚合并写入变更的规格 |
| `jpa` | [JpaTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-jpa/src/main/java/io/ddd4j/javalin/sample/infrastructure/jpa/JpaTradeSession.java) | 实体映射、悲观锁和回滚 |
| `panache` | [PanacheTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-panache/src/main/java/io/ddd4j/javalin/sample/infrastructure/panache/PanacheTradeSession.java) | Quarkus 构建时增强、CDI 和 JTA，HTTP 仍由 Javalin 提供 |
| `r2dbc` | [R2dbcTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/javalin/sample/infrastructure/r2dbc/R2dbcTradeSession.java) | 按订阅开启事务，取消时回滚并释放行锁 |

### 观察 CQRS 的投影时机

在新实例上重跑[创建商品和订单](#samples)的第一组请求。创建 `T1` 仍返回 201，随后查询却返回 404。订单明细查询读取独立投影，写入订单不会自动刷新它。

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-sample-cqrs -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh cqrs 7070
```

在请求终端沿用 `tenant` 和 `api`，重建投影后再次查询。此时返回 200 和 `AWAITING_PAYMENT`。支付后需再次重建才能在投影中看到 `CONFIRMED`。

```bash
curl -siS -X POST -H "$tenant" "$api/projections/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

<a id="architecture"></a>

## 从 HTTP 请求到领域事件

| 位置 | 代码入口 | 职责 |
| --- | --- | --- |
| 启动 | [CatalogApplication](ddd4j-javalin-samples/ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java) | 选择交易会话、身份来源与路由 |
| HTTP | [JavalinCatalogRoutes](ddd4j-javalin-samples/ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/javalin/JavalinCatalogRoutes.java) | 解析租户、路径参数与请求体，返回 HTTP 状态 |
| 应用 | [CatalogService](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java) | 在同一事务中协调报价与订单写入 |
| 领域 | [GoodsSpu](ddd4j-javalin-samples/ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java) | 维护商品规格、报价和限量规则 |
| 查询 | [CatalogOrderView](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/projection/CatalogOrderView.java) | 从订单快照构建可重新生成的读模型 |

支付重试由订单校验首次确认的金额和支付键。重复请求复用确认结果，两次请求合计只发布一次 `TradeOrderPaymentConfirmed`。需要研究事件持久化和重发时，查看独立的 [Order Outbox 示例](ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox/)。它使用另一套订单模型，提供内存和 PostgreSQL 两种装配。

<a id="configuration"></a>

## 配置与身份认证

`run(args, basePackages, ...)` 使用 [Ddd4jJavalinPropertiesLoader](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesLoader.java) 读取配置。优先级从低到高为类路径 `application.properties`、环境变量、JVM 系统属性、命令行端口。快速开始传入了显式配置对象，仍可用 `--port 7071` 覆盖端口。

```properties
ddd4j.web.javalin.host=127.0.0.1
ddd4j.web.javalin.port=7070
ddd4j.web.javalin.health-endpoint=true
```

环境变量示例为 `DDD4J_WEB_JAVALIN_PORT`。`/health/liveness` 表示进程存活，`/health/readiness` 返回 200 或 503。商品示例检查数据库可用性。生产模式启用 CORS 时需要明确列出允许的来源，启用幂等保护时需要 `SHARED` 模式和共享存储。详见 [Ddd4jJavalinPropertiesValidator](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesValidator.java)。

### 选择一个身份来源

| 选择 | 示例或模块 | 使用边界 |
| --- | --- | --- |
| Sa-Token | [`satoken`](ddd4j-javalin-samples/ddd4j-javalin-sample-satoken/) | 基于会话授权，在退出时撤销会话 |
| Shiro | [`shiro`](ddd4j-javalin-samples/ddd4j-javalin-sample-shiro/) | 请求结束时恢复线程上的主体 |
| 原生 JWT | [`auth-jwt`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-jwt/README.md) | 本地校验 Bearer 令牌。删除客户端令牌不会撤销其他有效副本 |
| OIDC | [`auth-oidc`](ddd4j-javalin-auth/ddd4j-javalin-auth-oidc/) | 独立兼容模块，使用远程 JWKS |

在[商品交易指南](ddd4j-javalin-samples/README.md)中分别运行 `satoken` 和 `shiro`。启动脚本会要求为两个临时账号输入不同口令。租户来自认证主体。演示会话保存在本机内存，重启后需重新登录。

**迁移说明**　原 `auth-security` 和 `sample-auth-security` 分别迁移到 `auth-jwt` 和 `sample-auth-jwt`。把 Spring SecurityContext 桥接改为 Bearer 校验和 `SubjectKit`。PF4J 模块保留原坐标，扩展改用 `ExtensionPoint` 和 Javalin `Context`。需要 Spring 的代理和 HTTP 类型不再传递引入。

<a id="modules"></a>

## Maven 模块

| 模块 | 何时使用 |
| --- | --- |
| [`ddd4j-javalin-bom`](ddd4j-javalin-bom/pom.xml) · [`ddd4j-javalin-dependencies`](ddd4j-javalin-dependencies/pom.xml) | 管理适配器与第三方库版本 |
| [`ddd4j-javalin-ddd`](ddd4j-javalin-ddd/pom.xml) · [`ddd4j-javalin-core`](ddd4j-javalin-core/pom.xml) | 接入领域基础类型和 Guice 运行时 |
| [`ddd4j-javalin-web`](ddd4j-javalin-web/pom.xml) | 启动 Javalin、定制路由、管理请求生命周期 |
| [`ddd4j-javalin-data`](ddd4j-javalin-data/pom.xml) · [`ddd4j-javalin-cache`](ddd4j-javalin-cache/pom.xml) | 按需装配持久化、数据权限和缓存 |
| [`ddd4j-javalin-auth`](ddd4j-javalin-auth/pom.xml) | 组合身份接口、认证适配器和许可证校验 |
| [`ddd4j-javalin-mq`](ddd4j-javalin-mq/pom.xml) | 选择消息客户端，验证发布与消费 |
| [`ddd4j-javalin-extensions`](ddd4j-javalin-extensions/pom.xml) | 接入 PF4J、QLExpress、二维码或文件校验 |
| [`ddd4j-javalin-testcontainers`](ddd4j-javalin-testcontainers/pom.xml) · [`ddd4j-javalin-test-transport`](ddd4j-javalin-test-transport/pom.xml) | 测试用容器与 Docker 客户端传输层 |
| [`ddd4j-javalin-parent`](ddd4j-javalin-parent/pom.xml) · [`ddd4j-javalin-samples`](ddd4j-javalin-samples/pom.xml) | 查看构建约定和独立示例清单 |

<a id="versions"></a>

## 版本兼容矩阵

| 分支 | JDK | Javalin | Jetty | Guice | DDD4J | Maven Wrapper |
| --- | --- | --- | --- | --- | --- | --- |
| [`feature/6.7.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/6.7.x) | 17 | 6.7.0 | 11.0.26 | 5.1.0 | 1.0.x | 3.9.16 |
| [`feature/7.1.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.1.x) | 17 | 7.1.0 | 12.1.13 | 7.0.0 | 2.0.x | 3.9.16 |
| [`feature/7.2.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x) | 21 | 7.2.3 | 12.1.13 | 7.0.0 | 3.0.x | 4.0.0-rc-6 |

6.7.x 和 7.1.x 使用 Maven 3 的 `<modules>`。7.2.x 使用 Maven 4 的 `<subprojects>` 和 POM 4.1.0。上表列出独立适配器的运行依赖。DDD4J 主仓内置的示例另有版本矩阵。

> **Jetty 11 风险**　本分支的 HTTP 和 WebSocket 组件保留 11.0.26，仍受 CVE-2026-2332、CVE-2026-10050 等问题影响。部署前请核对 [Jetty 安全公告](https://jetty.org/security.html)及实际启用的组件。有权访问维护版的团队需统一更新 `jetty11.version` 并复验。

<a id="tests"></a>

## 构建与测试

为完整测试准备 Docker、Python 3 和独立的本机 Redis，把 `TEST_REDIS_PORT` 设为其端口。先核对默认 JWT_SIMPLE 模式的 Sa-Token 报告。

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

单独运行 Session 模式会刷新测试报告。先保存上一步的 JWT 结果。

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-auth-satoken -am test \
  -DskipTests=false -Dsurefire.skip=false -Dtest=SaTokenHttpRedisTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dddd4j.test.satoken.session=true \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
```

保存集成测试证据后再运行质量检查。可通过环境变量 `NVD_API_KEY` 配置访问。

```bash
./mvnw -B -ntp clean verify -Pquality \
  -DskipTests=false -Dsurefire.skip=false \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
python3 scripts/verify_satoken_redis.py
```

完整验证会重新打包示例。可在 [示例检查脚本](scripts/verify-catalog-samples.py) 查看九个入口的仓储隔离规则。排查单个消息队列时，使用 `-pl :ddd4j-javalin-mq-kafka -am` 限定集成测试范围，随后运行 `python3 scripts/verify_mq_it.py --broker kafka`。

检查 JaCoCo 覆盖率、SpotBugs 高优先级告警和 OWASP 报告。`quality` 中 Dependency-Check 的 `failBuildOnCVSS=11` 只报告漏洞，分析失败仍会阻断。[每周检查](.github/workflows/weekly-dependencies.yml)另按[分支策略](.github/dependency-policy.json)应用 CVSS 7 门槛。

[GitHub CI](.github/workflows/ci.yml) 先打包并用 Redis 核对登录、续期、撤销和租户隔离，再独立检查 Kafka、RabbitMQ、ActiveMQ、Pulsar、NATS、SQS、Redis Stream、MQTT 和 RocketMQ。九项均须有实际收发报告。SQS 使用 LocalStack。ONS 和 TDMQ 需要云端资源，Mica MQTT 的已知问题另行跟踪。

RabbitMQ 还验证拒绝确认与重投，Redis Stream 验证待处理消息恢复。[Sa-Token 检查](scripts/verify_satoken_redis.py) 会检查实际类路径和具名用例，要求 Bouncy Castle 的 `bcprov`、`bcpkix`、`bcutil` 使用一致的 jdk18on 版本。另有[独立集成测试](.github/workflows/integration-it.yml)。

<a id="docs"></a>

## 文档与社区

[架构](docs/architecture.md) · [请求生命周期](docs/javalin-flow.md) · [版本选型](docs/javalin-version-matrix.md) · [交易示例](ddd4j-javalin-samples/README.md) · [容器与镜像](docs/testcontainers-guide.md) · [设计与历史](docs/superpowers/)

当前为 **internal beta**。正式发布前，请按[发布手册](RELEASE.md)和[生产验收说明](docs/superpowers/specs/2026-08-16-production-readiness-design.md)核对上游制品、空缓存构建、外部服务和部署配置。

### 参与贡献

在 [Issues](https://github.com/ddd-4-java/ddd4j-javalin/issues) 中提供分支、JDK、复现命令和脱敏后的预期与实际结果。向对应维护线提交 [Pull Request](https://github.com/ddd-4-java/ddd4j-javalin/pulls) 时请附上回归测试。

### 许可证

[Apache License 2.0](LICENSE)
