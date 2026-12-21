<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j-javalin"><img src="https://raw.githubusercontent.com/ddd-4-java/ddd4j-javalin/4582919813642bdaf60e1630558893eb5d2b6205/docs/assets/brand/ddd4j-javalin-logo.png" width="100" alt="DDD4J Javalin"></a>
</p>

<h1 align="center">DDD4J Javalin</h1>

<p align="center"><strong>用 Javalin 写 HTTP 接口，用 Guice 装配领域服务、仓储与事件处理器</strong></p>

<p align="center">
  <a href="#versions"><img src="https://img.shields.io/badge/Java-17%20%7C%2021-ED8B00" alt="Java 17 / 21"></a>
  <a href="#versions"><img src="https://img.shields.io/badge/Javalin-6.7%20%7C%207.1%20%7C%207.2-1C60D3" alt="Javalin 6.7 / 7.1 / 7.2"></a>
  <a href="#samples"><img src="https://img.shields.io/badge/Sample%20modules-26-008C86" alt="26 sample modules"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.en.md">English</a> ·
  <a href="#versions">版本选择</a> ·
  <a href="#quickstart">快速开始</a> ·
  <a href="#orders">订单实战</a> ·
  <a href="#stores">持久化</a> ·
  <a href="#samples">更多示例</a> ·
  <a href="#modules">模块</a> ·
  <a href="#integration">接入</a> ·
  <a href="#community">参与贡献</a>
</p>

**DDD4J Javalin** 把 [DDD4J](https://github.com/ddd-4-java/ddd4j) 的聚合、命令和领域事件接入 [Javalin](https://javalin.io/)。路由处理 HTTP 请求，应用服务划定事务边界，[Guice](https://github.com/google/guice) 把仓储接口绑定到选定的实现。

商品改价后，已下单的顾客该付多少钱？[订单示例](#orders)用一次下单和两次改价展示成交价快照、库存占用和支付重试。切换到 JPA、MyBatis、MyBatis-Plus、Panache 或 R2DBC，可以用同一组请求核对结果。

<p align="center">
  <img src="assets/ddd4j-javalin-layers.zh-CN.svg" width="100%" alt="Javalin 应用处理路由与事务，DDD4J Javalin 通过 Guice 装配适配器，DDD4J 定义聚合、仓储与事件。">
</p>

<a id="versions"></a>

## 选择版本分支

**`master` 是项目导航页。** 下文的模块和示例位于三条维护分支。先按 JDK 和现有依赖选一行，再打开对应的指南。每条线都提供中英文说明。

| 分支指南 | JDK | Javalin | Jetty | Guice | DDD4J | Maven Wrapper |
| --- | --- | --- | --- | --- | --- | --- |
| [`feature/7.2.x`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.md) | 21 | 7.2.3 | 12.1.13 | 7.0.0 | 3.0.x | 4.0.0-rc-6 |
| [`feature/7.1.x`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.md) | 17 | 7.1.0 | 12.1.13 | 7.0.0 | 2.0.x | 3.9.16 |
| [`feature/6.7.x`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.md) | 17 | 6.7.0 | 11.0.26 | 5.1.0 | 1.0.x | 3.9.16 |

- **7.2.x** 适合使用 JDK 21 和 DDD4J 3 的项目。JPA 和 Panache 示例使用 `jakarta.persistence`。Maven 4 使用 POM 4.1.0 和 `<subprojects>`，请用仓库的 `./mvnw` 构建。
- **7.1.x** 在 JDK 17 上使用 Javalin 7、Jetty 12 和 Guice 7。与 7.2.x 共用 `config.routes` 路由写法和 `jakarta.persistence` 接口，保留 Maven 3 和 DDD4J 2。
- **6.7.x** 适合仍依赖 Javalin 6、Guice 5 或 DDD4J 1 的应用。用 `config.router.mount(...)` 注册路由，JPA 和 Panache 示例保留 `javax.persistence`。此线保留 Jetty 11.0.26，部署前请按实际启用的组件核对 [Jetty 安全公告](https://jetty.org/security.html)。

只想运行一条不依赖数据库的 `/ping` 路由？按分支打开完整 Java 示例　[7.2.x](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.md#quickstart) · [7.1.x](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.md#quickstart) · [6.7.x](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.md#quickstart)

<a id="quickstart"></a>

## 快速开始 · 运行本地交易服务

下例选用 `feature/7.2.x`。使用 JDK 17 时把第一行改为 `branch=feature/7.1.x` 或 `branch=feature/6.7.x`。请准备 Bash、Docker、OpenSSL 和 curl，确保 Maven 能解析所选分支的 DDD4J 和 Easy4J 快照依赖。

```bash
branch=feature/7.2.x
git clone --branch "$branch" --single-branch https://github.com/ddd-4-java/ddd4j-javalin.git
cd ddd4j-javalin
./mvnw -B -ntp -pl :ddd4j-javalin-sample-basic -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh basic 7070
```

`basic` 使用 MyBatis-Plus。[启动脚本](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/run-local.sh) 创建独立的 `mysql:8.0.36` 容器，生成随机口令并将数据库端口绑定到本机。保持此终端运行。结束时按 Ctrl+C，脚本会清理临时容器及其数据。

> 普通模式和 CQRS 模式信任本机的 `X-Tenant-Id` 请求头，示例会自动建表。仅在本地演示环境使用这些设置。

<a id="orders"></a>

## 亲手验证一笔订单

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

## 保持订单接口不变，切换持久化实现

在第一个终端按 Ctrl+C，回到仓库根目录。将 `store` 设为下表任一入口。每个运行包只装配一种交易仓储，启动后可重放[订单请求](#orders)。下文源码链接指向 `feature/7.2.x`。

```bash
store=jpa
./mvnw -B -ntp -pl ":ddd4j-javalin-sample-$store" -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh "$store" 7070
```

| `store` | 交易会话 | 实现要点 |
| --- | --- | --- |
| [`jpa`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-jpa) | [JpaTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-jpa/src/main/java/io/ddd4j/javalin/sample/infrastructure/jpa/JpaTradeSession.java) | 实体映射、悲观锁与事务回滚 |
| [`mybatis`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis) | [MybatisTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatis/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatis/MybatisTradeSession.java) | 用同一 SQL 会话写入订单主表与明细 |
| [`mybatisplus`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-mybatisplus) | [MybatisPlusTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatisplus/MybatisPlusTradeSession.java) | 按租户加载聚合，保存变更的 SKU |
| [`panache`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-panache) | [PanacheTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-panache/src/main/java/io/ddd4j/javalin/sample/infrastructure/panache/PanacheTradeSession.java) | 由 Quarkus 增强实体，CDI 和 JTA 管理持久化，Javalin 处理 HTTP |
| [`r2dbc`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-r2dbc) | [R2dbcTradeSession](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/javalin/sample/infrastructure/r2dbc/R2dbcTradeSession.java) | 按订阅开启事务，在取消时回滚并释放行锁 |

### 沿着一次下单读源码

| 模块后缀 | 入口 | 职责 |
| --- | --- | --- |
| `sample-bootstrap` | [CatalogApplication](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java) | 选择仓储、认证方式和路由。 |
| `sample-adapter-http` | [JavalinCatalogRoutes](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/javalin/JavalinCatalogRoutes.java) | 读取租户、路径参数和请求体，把结果转为 HTTP 响应。 |
| `sample-app` | [CatalogService](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java) | 在同一事务内取得报价、检查数量并保存订单。 |
| `sample-domain` | [GoodsSpu](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java) | 维护规格、单价与可售上限。 |
| `sample-app` | [CatalogOrderView](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/projection/CatalogOrderView.java) | 从订单快照生成可重建的查询投影。 |

`sample-client` 定义请求和响应契约，`sample-infrastructure-common` 提供共用的数据库支持，`sample-testkit` 复用测试场景。它们和上面的四个业务模块、五个持久化实现一起，构成 12 个共享模块。

<a id="samples"></a>

## 示例选读 · 查询、鉴权与事件

三条线的 [Maven 示例清单](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/pom.xml) 都包含 26 个子模块。除了 12 个共享模块，还有 9 个可用 `run-local.sh` 启动的交易应用和 5 个独立示例。

### 九个交易入口

[`basic`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-basic)、[`cqrs`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-cqrs)、[`satoken`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-satoken) 和 [`shiro`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-shiro) 默认使用 MyBatis-Plus。其余五个入口见[持久化表](#stores)。要运行前四种模式中的任意一种，把[切换持久化](#stores)命令中的 `store` 设为相应入口名。

**观察 CQRS 的读写时差。** 设 `store=cqrs` 并重新打包、启动。在新库上只重复[第 1 步](#orders)。创建 `T1` 返回 `201`，紧接着查询返回 `404`，此时读模型还没有这笔订单。在请求终端重建投影后再查询。

```bash
curl -siS -X POST -H "$tenant" "$api/projections/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

查询现在返回 `200` 和 `AWAITING_PAYMENT`。支付后需再次重建投影才能读到 `CONFIRMED`。

**切换到会话鉴权。** 用 `satoken` 或 `shiro` 启动时，按提示为 `writer` 和 `reader` 设置两个不同的临时口令。按[交易指南](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/README.md)登录。租户来自登录主体。Sa-Token 示例演示退出撤销，Shiro 示例演示请求结束时恢复线程主体。内存会话随进程退出而失效。

### 五个独立示例

| 示例后缀 | 适合研究的问题 |
| --- | --- |
| [`auth-satoken`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-auth-satoken) · [`auth-shiro`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-auth-shiro) | 分别查看两个鉴权适配器的独立接入方式。 |
| [`auth-jwt`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-auth-jwt/README.md) | 本地校验 Bearer 令牌，访问订单读取接口。 |
| [`order-outbox`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox) | 对比内存与 PostgreSQL 装配，跟踪订单事件的保存和重发。这套订单模型独立于商品交易示例。 |
| [`mybatis-testcontainers`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-samples/ddd4j-javalin-sample-mybatis-testcontainers) | 用 MyBatis-Plus 和容器数据库验证用户仓储与 Mapper 的配合。 |

业务示例提供 Sa-Token、Shiro 和原生 JWT 三种鉴权方式。需要通过远程 JWKS 验签时，可单独接入 [OIDC 兼容模块](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x/ddd4j-javalin-auth/ddd4j-javalin-auth-oidc)。

<a id="modules"></a>

## 按需选择 Maven 模块

以下模块共用 `io.ddd4j.javalin` 组名。表中省略 `ddd4j-javalin-` 前缀，点击名称可查看相应的 POM。

| 模块 | 用途 |
| --- | --- |
| [`bom`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-bom/pom.xml) · [`dependencies`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-dependencies/pom.xml) · [`parent`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-parent/pom.xml) | 统一适配器版本、第三方依赖版本和构建约定。 |
| [`ddd`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-ddd/pom.xml) · [`core`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-core/pom.xml) | 接入领域类型、Guice 绑定、启动与逆序关闭。 |
| [`web`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-web/pom.xml) | 注册路由，管理请求上下文、异常转换和健康检查。 |
| [`data`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-data/pom.xml) · [`cache`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-cache/pom.xml) | 接入 JPA、MyBatis-Plus、Panache、数据权限和加密。通过 Guice 装配 CacheKit。 |
| [`auth`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-auth/pom.xml) | 按需组合身份接口、认证适配器与许可证校验。 |
| [`mq`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-mq/pom.xml) | 接入消息客户端。按业务选择 Kafka、RabbitMQ、Pulsar、Redis Stream、SQS 等。 |
| [`extensions`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-extensions/pom.xml) | 接入 PF4J、QLExpress、Excel、二维码、校验和监控。 |
| [`testcontainers`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-testcontainers/pom.xml) · [`test-transport`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-test-transport/pom.xml) | 提供测试容器和 Docker 客户端传输层，仅供测试使用。 |
| [`samples`](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/pom.xml) | 对照共享业务模块、不同存储和独立示例的装配。 |

<a id="integration"></a>

## 接入已有 Java 项目

在 `dependencyManagement` 中导入同一分支的 BOM，然后声明需要的模块。下例适用于 7.2.x。使用 7.1.x 或 6.7.x 时，将版本替换为 `7.1.x.20260630-SNAPSHOT` 或 `6.7.x.20260630-SNAPSHOT`。如果快照尚未发布，在对应分支根目录先执行 `./mvnw -B -ntp -pl :ddd4j-javalin-bom,:ddd4j-javalin-web -am install`。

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

用 [JavalinConfigCustomizer](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/JavalinConfigCustomizer.java) 注册路由，把处理器绑定到 Guice，再由 [Ddd4jJavalinApplication](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java) 启动服务。下面是两个版本的路由片段，完整的配置、导入和启动命令见[各分支指南](#versions)。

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

用 `/health/liveness` 检查进程存活，用 `/health/readiness` 判断能否接收请求。应用退出时调用 `app.stop()` 关闭运行时。接入真实环境前，按[发布指南](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/RELEASE.md)核实认证与租户来源、数据库迁移、共享会话和幂等存储。

<a id="community"></a>

## 文档、测试与贡献

[架构](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/docs/architecture.md) · [请求生命周期](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/docs/javalin-flow.md) · [交易指南](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/ddd4j-javalin-samples/README.md) · [容器测试](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/docs/testcontainers-guide.md)

| 分支 | 模块 | 业务示例 | 数据访问 | 验证 | 工作流 |
| --- | --- | --- | --- | --- | --- |
| [`feature/7.2.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x) | [模块清单](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.md#modules) | [订单示例](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.md#samples) | [持久化与 CQRS](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.md#stores) | [测试命令](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/README.md#tests) | [CI](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/.github/workflows/ci.yml) |
| [`feature/7.1.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.1.x) | [模块清单](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.md#modules) | [订单示例](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.md#samples) | [持久化与 CQRS](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.md#stores) | [测试命令](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/README.md#tests) | [CI](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.1.x/.github/workflows/ci.yml) |
| [`feature/6.7.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/6.7.x) | [模块清单](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.md#modules) | [订单示例](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.md#samples) | [持久化与 CQRS](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.md#stores) | [测试命令](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/README.md#tests) | [CI](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/6.7.x/.github/workflows/ci.yml) |

项目当前处于 **内部 Beta** 阶段。[持续集成](https://github.com/ddd-4-java/ddd4j-javalin/blob/feature/7.2.x/.github/workflows/ci.yml) 使用真实 Redis 检查会话，并分别检查 Kafka、RabbitMQ、ActiveMQ、Pulsar、NATS、SQS、Redis Stream、MQTT 和 RocketMQ 的收发。SQS 使用 LocalStack。

欢迎在 [Issues](https://github.com/ddd-4-java/ddd4j-javalin/issues) 中附上分支、JDK、最小复现命令和脱敏后的结果。提交 [Pull Request](https://github.com/ddd-4-java/ddd4j-javalin/pulls) 时请选择对应的 `feature/*` 维护分支，并附上相关回归测试。

### 许可证

[Apache License 2.0](LICENSE)
