# Javalin 商品交易示例

从 [CatalogApplication](ddd4j-javalin-sample-catalog/src/main/java/io/ddd4j/javalin/sample/catalog/CatalogApplication.java) 开始。四种模式运行同一套商品与订单业务。第一次建议先跑 `plain`，再切换 `cqrs` 观察写入与查询之间的差别，最后对照两种会话引擎。

| 第一个启动参数 | 交易入口 | 租户来源 | 观察重点 |
| --- | --- | --- | --- |
| `plain` | `CatalogApi` | 单个 `X-Tenant-Id` | 商品与 SKU 同一事务、金额使用分、支付重试、取消与履约 |
| `cqrs` | `CatalogCqrs` 加 `JavalinCommandBus` | 单个 `X-Tenant-Id` | 写模型提交后显式重建投影，查询只读取投影 |
| `satoken` | `CatalogApi` 加 `Ddd4jSaTokenJavalinModule(true)` | Sa-Token 会话的 `AuthPrincipal` | 请求过滤器绑定身份、权限检查、退出撤销 |
| `shiro` | `CatalogApi` 加 `Ddd4jShiroJavalinModule` | Shiro 会话的 `AuthPrincipal` | 每请求绑定主体并在 `finally` 恢复原线程状态 |

四种模式都只监听 `127.0.0.1`。前两种显式信任演示请求头，仅用于本地教学。后两种使用临时演示账号与本机内存会话，重启后要重新登录。请勿将示例账户源、请求头信任策略或自动建表配置用于生产。

## 1. 启动

从 `ddd4j-javalin` 根目录执行。使用 JDK 21、仓库的 Maven 4 Wrapper、能解析 DDD4J 3.0.x SNAPSHOT 的 Maven 配置、本地 Docker 和 OpenSSL。

```bash
./mvnw -U -pl :ddd4j-javalin-sample-catalog -am package -DskipTests=false -Dsurefire.skip=false
demo=ddd4j-javalin-samples/ddd4j-javalin-sample-catalog
bash "$demo/run-local.sh" plain 7070
```

[run-local.sh](ddd4j-javalin-sample-catalog/run-local.sh) 生成临时数据库口令，启动独立的 `mysql:8.0.36` 容器并等待数据库可查询。MySQL 端口只映射到本机随机端口。数据目录放在上限为 768 MiB 的内存盘上。按 Ctrl+C 停服并删除本次演示容器。每次重跑脚本都是新库。认证模式会要求输入两个不同的临时口令。

若已有本机**专用空演示库** `ddd4j_catalog`，可在当前终端配置 `CATALOG_JDBC_URL`、`CATALOG_DB_USER`、`CATALOG_DB_PASSWORD`。认证模式还需 `CATALOG_WRITER_PASSWORD` 和 `CATALOG_READER_PASSWORD`。请使用安全的环境变量注入方式。共享 `CatalogDatabase` 会补建缺失的表，禁止连接业务数据库。用同一演示库重启可观察数据库与内存投影的不同生命周期。

```bash
java -cp "$demo/target/classes:$demo/target/lib/*" io.ddd4j.javalin.sample.catalog.CatalogApplication cqrs 7070
```

打包阶段仅把运行依赖复制到 `target/lib`，保留上游 `META-INF/services` 中的支付幂等策略。缺少数据库设置、误选其他库名、模式或端口非法均拒绝启动。启动失败先核对 JDK、Maven SNAPSHOT 和数据库连接，再检查端口是否占用。

## 2. 普通交易

另开终端执行。`/health/liveness` 表明进程存活，`/health/readiness` 包含连接池真实取连接与有效性检查，返回 200 或 503。

```bash
host=http://127.0.0.1:7070
api="$host/orders/catalog"
curl -i "$host/health/readiness"
tenant='X-Tenant-Id: north'
json='Content-Type: application/json'
goods='{"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}'
order='{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'
curl -i -H "$tenant" -H "$json" -d "$goods" "$api/goods/G1"
curl -i -H "$tenant" "$api/goods/G1"
curl -i -H "$tenant" -H "$json" -d "$order" "$api/orders/T1"
curl -i -H "$tenant" "$api/orders/T1"
```

创建成功均返回 201。订单为 `AWAITING_PAYMENT`，`grossAmountCent` 为 2500，明细保留单价快照 1250。换门店下单返回 404。重复提交相同订单号返回 409。

```bash
for attempt in 1 2; do
  curl -i -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' \
    -d '{"paidAmountCent":2500}' "$api/orders/T1/payment"
done
curl -i -X POST -H "$tenant" "$api/orders/T1/fulfill"
curl -i -X POST -H "$tenant" "$api/orders/T1/cancel"
curl -i -H "$tenant" -H "$json" -d "$order" "$api/orders/T2"
curl -i -X POST -H "$tenant" "$api/orders/T2/cancel"
```

支付缺少 `Idempotency-Key` 返回 400。两次等额确认都返回 200，订单为 `CONFIRMED`，只产生一次 `TradeOrderPaymentConfirmed`。共享策略把此路径交给订单事务决定重试结果。此处并未提供任意请求键的通用响应回放。履约后 `fulfillmentState` 为 `FULFILLED`，再取消返回 409。未支付的 T2 可以取消。

```bash
curl -i -H "$tenant" -H "$json" -d "$goods" "$api/goods/G2"
curl -i -H "$tenant" "$api/goods/G2"
curl -i -H 'X-Tenant-Id: south' "$api/goods/G1"
```

G2 复用已存在的 SKU 编码，返回 409。随后查 G2 应得 404，可验证先插入的商品主行已回滚。另一租户查询 G1 也应得 404。

## 3. 在三种持久化实现上运行商品管理

`CATALOG_STORE` 决定管理请求的事务实现。第一个启动参数决定交易端点和身份来源。这两个选择可以组合。每轮只启动一个进程，换存储时先停掉上一轮。

| 存储 | 商品写入 | 资源与失败处理 |
| --- | --- | --- |
| `jpa`（默认） | [JpaCatalogStore](ddd4j-javalin-sample-catalog/src/main/java/io/ddd4j/javalin/sample/catalog/JpaCatalogStore.java) 在 `JpaTransactionTemplate` 中执行带租户条件的 JPQL 和悲观写锁 | 与交易共用 Hikari 数据源。结束时先关闭实体管理器工厂，再关闭池 |
| `panache` | [PanacheCatalogStore](ddd4j-javalin-sample-panache/src/main/java/io/ddd4j/javalin/sample/catalog/PanacheCatalogStore.java) 使用增强的 `PanacheRepositoryBase.find().withLock()` 和 `PanacheTransactions.requiringNew` | 独立 Quarkus 进程内嵌 Javalin。CDI 仓储必须加入 JTA，数据源地址须与交易库相同 |
| `r2dbc` | [R2dbcCatalogStore](ddd4j-javalin-sample-catalog/src/main/java/io/ddd4j/javalin/sample/catalog/R2dbcCatalogStore.java) 使用 `r2dbc-mysql`、`R2dbcTransactions`、`FOR UPDATE` 和 Javalin `future` | 每次订阅使用一个连接。失败或取消触发回滚。上限 6 个并发维护事务，超时 12 秒，超限返回 503 |

同一笔维护请求只走一个后端。商品创建、单笔查询、下单、支付、取消、履约沿用本版本的 MyBatis 交易仓储。R2DBC 的响应式边界是商品维护和分页，传统交易仍为同步请求。三条路径都使用同一专用库中的 `goods_spu`、`goods_sku`、`trade_order`、`trade_order_item`。启动和就绪探测同时核对交易连接及所选后端的表访问。

在仓库根目录执行以下任一普通启动命令。依赖先按第 1 节打包。

```bash
demo=ddd4j-javalin-samples/ddd4j-javalin-sample-catalog
CATALOG_STORE=jpa bash "$demo/run-local.sh" plain 7070
# 停止上一轮后再执行
CATALOG_STORE=r2dbc bash "$demo/run-local.sh" plain 7070
```

### 启动 Panache

[增强应用](ddd4j-javalin-sample-panache/pom.xml) 使用可选的 `catalog-panache` 配置单独构建，默认 53 个模块的运行时无需装配 JTA。先将当前分支的宿主安装到本地 Maven 仓库，再用同一个仓库构建 Quarkus 应用。改过宿主后须重新执行这两步。Maven 4 需要在同一轮构建中解析 catalog 的父模型和传递依赖，第二步须保留两个模块。以下命令只做本地构建。

```bash
./mvnw -pl :ddd4j-javalin-sample-catalog -am install -DskipTests=false -Dsurefire.skip=false \
  -Pjavalin-integration-tests -Dit.test=CatalogHttpIT -Dfailsafe.failIfNoSpecifiedTests=false
./mvnw -Pcatalog-panache,javalin-integration-tests -pl :ddd4j-javalin-sample-catalog,:ddd4j-javalin-sample-panache \
  clean verify -DskipTests=false -Dsurefire.skip=false -Dit.test=CatalogHttpIT -Dfailsafe.failIfNoSpecifiedTests=false
CATALOG_STORE=panache bash ddd4j-javalin-samples/ddd4j-javalin-sample-catalog/run-local.sh plain 7070
```

普通类路径缺少增强服务时启动失败。适配器不自动切换存储。独立启动增强包时设置 `CATALOG_STORE=panache`、`CATALOG_MODE`、`CATALOG_PORT` 和第 1 节列出的演示库变量。请勿另行覆盖 Quarkus 数据源。

### 复现分页、改价回滚、限量与取消

在新启动的 `plain` 实例上，另开一个终端按顺序执行。使用独立租户 `demo`。同一实例重复演示时请换租户，业务编码保留唯一约束。

```bash
api=http://127.0.0.1:7070/orders/catalog
product="$api/goods/LUNCH"
headers=(-H 'X-Tenant-Id: demo' -H 'Content-Type: application/json')
line='{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'
curl -fsS "${headers[@]}" -d '{"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}' "$product"
curl -fsS "${headers[@]}" -d '{"skus":[{"skuCode":"S2","skuName":"Weekend","salePriceCent":900}]}' "$product/skus"
curl -fsS "${headers[@]}" "$api/goods?name=Lunch&page=1&size=1"
curl -fsS "${headers[@]}" -d '["LUNCH"]' "$api/goods/query/batch"
curl -fsS "${headers[@]}" -X PUT -d '{"spuName":"Lunch set"}' "$product"
curl -fsS "${headers[@]}" -d "$line" "$api/orders/BEFORE"

# 故意使第二项失败。应答 404，读回 S1 仍为 1250 分。
curl -i "${headers[@]}" -X PUT -d '{"prices":{"S1":1600,"MISSING":1}}' "$product/skus/prices"
curl -fsS "${headers[@]}" "$product"
curl -fsS "${headers[@]}" -X PUT -d '{"prices":{"S1":1600,"S2":800}}' "$product/skus/prices"
curl -fsS "${headers[@]}" "$api/orders/BEFORE"

# 上限 4，已有 2 份，新增 2 份后剩余 0。再次购买返回 409。
stock="$product/skus/S1/stock"
curl -fsS "${headers[@]}" -X PUT -d '{"stockMode":"LIMITED","stockLimit":4}' "$stock"
curl -fsS "${headers[@]}" -d "$line" "$api/orders/AFTER"
curl -fsS "${headers[@]}" "$stock"
curl -i "${headers[@]}" -d "$line" "$api/orders/OVER"
curl -fsS "${headers[@]}" "$api/orders?state=AWAITING_PAYMENT&page=1&size=10"
curl -fsS "${headers[@]}" -X POST "$api/orders/BEFORE/cancel"
curl -fsS "${headers[@]}" "$stock"

# 下架后不能下单。最后一个规格禁止单独移除。逻辑删除商品保留成交快照。
curl -fsS "${headers[@]}" -X PUT -d '{"onSale":false}' "$product/sale"
curl -i "${headers[@]}" -d "$line" "$api/orders/OFF"
curl -fsS "${headers[@]}" -X PUT -d '{"onSale":true}' "$product/sale"
curl -fsS "${headers[@]}" -X DELETE "$product/skus/S2"
curl -i "${headers[@]}" -X DELETE "$product/skus/S1"
curl -fsS "${headers[@]}" -X DELETE "$product"
curl -fsS "${headers[@]}" "$api/orders/AFTER"
```

核对 `BEFORE` 的单价为 1250 分，`AFTER` 的总额为 3200 分。取消前共有两笔待付款订单，失败的 `OVER` 查询返回 404。取消后 `available` 恢复为 2。改名、上下架和规格变更返回更新后的商品摘要。逻辑删除商品返回 `true`。

- 分页从 1 开始，默认每页 20 个父记录，上限 100，偏移不得超过 2147483647。按主键倒序分页后再关联规格或明细，响应含 `current`、`size`、`total` 和 `records`。批量查询按商品编码升序。CQRS 的订单分页读业务表，单笔详情读显式投影。
- 批量编码、增加规格、批量价格每次接受 1 至 100 项。价格为非负整数分。重复 JSON 键、越界金额、删除最后一个规格返回 400。规格不存在或归属不符返回 404。冲突时整批回滚。
- `LIMITED` 需要非负整数 `stockLimit`，代表累计可售上限。`occupied` 汇总本租户、本规格未删除且未取消的订单明细。`UNLIMITED` 不限量，`UNSET` 暂停报价，两者均省略上限且 `available` 为 null。库存不等于仓库实物余额。没有额外仓储、补货或退款入库假设。
- [StockTransactions](ddd4j-javalin-sample-catalog/src/main/java/io/ddd4j/javalin/sample/catalog/StockTransactions.java) 在报价时锁住商品和规格，保存明细后复核合计。超限时事务回滚并返回 409。两个并发请求争最后两份时只有一笔能提交。订单事件只在交易提交后发布。

## 4. CQRS 读写分离

用 `bash "$demo/run-local.sh" cqrs 7070` 启动新库。先执行上面的创建商品和创建 T1 两条命令，再按以下顺序请求。

```bash
curl -i -H "$tenant" "$api/orders/T1"
curl -i -X POST -H "$tenant" "$api/projections/orders/T1"
curl -i -H "$tenant" "$api/orders/T1"
```

首次查询返回 404，重建后读到 `AWAITING_PAYMENT`。执行支付后、再次重建前仍读到旧状态。重复提交重建再查询得到 `CONFIRMED`。本例的 `CatalogOrderView` 在内存中，进程重启后从相同的数据库重新投影。这个入口只在 `cqrs` 模式安装。

## 5. Sa-Token 与 Shiro

分别用 `bash "$demo/run-local.sh" satoken 7070` 和 `bash "$demo/run-local.sh" shiro 7070` 测试。一次运行一个引擎。两种模式均可直接执行下面的 Python 3 示例。口令通过交互输入，会话令牌仅在客户端内存中传递。

```bash
python3 - <<'PY'
import getpass, json, urllib.error, urllib.request

def request(method, path, token=None, data=None, tenant=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["catalog-token"] = "Bearer " + token
    if tenant:
        headers["X-Tenant-Id"] = tenant
    raw = None if data is None else json.dumps(data).encode()
    req = urllib.request.Request("http://127.0.0.1:7070" + path, raw, headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=8) as r:
            body = r.read()
            print(method, path, r.status)
            return json.loads(body) if body else {}
    except urllib.error.HTTPError as failure:
        print(method, path, failure.code)
        return {}

def login(name):
    credentials = {"username": name, "password": getpass.getpass(name + " 临时口令 ")}
    return request("POST", "/auth/login", data=credentials)["token"]

goods = "/orders/catalog/goods/G1"
product = {"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}
request("GET", goods)
writer, reader = login("writer"), login("reader")
print(request("GET", "/auth/me", writer))
request("POST", goods, writer, product)
request("GET", goods, writer)
request("GET", goods, reader)
request("POST", goods, reader, product)
request("GET", goods, reader, tenant="north")
request("POST", "/auth/logout", writer)
request("GET", goods, writer)
PY
```

`writer` 属于 north，可读写。`reader` 属于 south，只能读本租户。无会话、错口令及已退出会话均为 401，越权写入和伪造租户头为 403，跨租户查询对方商品返回 404。登录时传入的客户端租户或角色不会成为服务端授权依据。

## 6. 模块与调用链

```mermaid
flowchart TD
    A[CatalogApplication] --> B[Ddd4jJavalinApplication + Guice]
    B --> C[CatalogPool 创建连接池]
    C --> D[StockTransactions 组装共享交易服务与下单事务]
    D --> E[CatalogRoutes]
    E --> F{身份与权限}
    F -->|拒绝| G[400 / 401 / 403]
    F -->|通过| H[CatalogApi 或 CatalogCqrs]
    F -->|维护| S{CATALOG_STORE}
    S --> P[JPA 或 Panache 或 R2DBC]
    P -->|失败| R[回滚全部变更]
    P -->|成功| Q[提交后响应]
    H --> I[CatalogService 与 TradeSession]
    I --> J[MyBatis 商品与订单主从表]
    J -->|唯一键冲突或库存不足| K[回滚并返回 409]
    J -->|提交| L[Guice 领域事件]
    H --> M[显式重建 CatalogOrderView]
    D -->|启动失败| N[Runtime 逆序关闭连接池与已启动组件]
    B -->|停止| N
```

| 上游参考 | 本线装配及边界 |
| --- | --- |
| `ddd4j-sample-client`、`domain`、`app` | 当前 3.0.x 的 `ddd4j-sample-order-domain` 和 `-application` 提供命令、查询、聚合、明细、服务和投影。 |
| `ddd4j-sample-bootstrap`、`adapter-http`、`testkit` | 本线使用 `-order-start`、`-order-adapter`、`-order-testkit`。路由只提取输入，响应透传 `Reply` 的 HTTP 状态与 JSON。集成测试使用 `SampleHttpTransport`。 |
| `infrastructure-common`、`infrastructure-mybatis` | 本线 `-order-jdbc` 中的 `CatalogDatabase` 创建 Mapper，管理租户上下文及事务。主从写入共享 SqlSession。 |
| `infrastructure-mybatisplus` | `sample-mybatis-testcontainers` 通过 `ddd4j-javalin-data-mybatisplus` 装配用户聚合仓储，见下文。商品交易使用 MyBatis。 |
| `infrastructure-jpa`、`infrastructure-panache`、`infrastructure-r2dbc` | 三种存储共用 `CatalogMaintenance` 和 `CatalogPages`，只在连接、锁和事务处使用各框架 API。 |
| `ddd4j-sample-quarkus`、`-cqrs`、`-satoken`、`-shiro` | 分别对应四种模式。HTTP 入口由 Javalin 注册，Guice 创建服务，宿主管理资源和请求上下文。 |

### 上游示例与各线差异

| Javalin 分支 | 宿主 | DDD4J 分支与比对提交 | Quarkus 增强平台 | 路由与持久化差异 |
| --- | --- | --- | --- | --- |
| 6.7.x | 6.7.0 · JDK 17 · Maven 3 | 1.0.x · `a3f08750d` | 1.13.7.Final | `config.router.mount`，独立 Panache 使用 javax，普通 JPA 使用 Jakarta，原生查询通过 Hibernate Session 共用 |
| 7.1.x | 7.1.0 · JDK 17 · Maven 3 | 2.0.x · `3b10d83da` | 3.40.1.2 | `config.routes`，Jakarta，显式 Maven 父坐标 |
| 7.2.x | 7.2.3 · JDK 21 · Maven 4 | 3.0.x · `4a69d5979` | 3.38.2 | `config.routes`，Jakarta，Maven 4 父坐标推断，增强模块单独匹配平台 ORM |

CodeGraph 按上述提交追踪了 `CatalogRuntime`、`CatalogService`、`CatalogEndpoints`、`CatalogCqrs` 和 `MybatisRepositories`。三条上游线的订单示例均由 domain、application、adapter、jdbc、start 和 testkit 六个工件构成。2.0.x 工作区的拆分示例提供分页、批量操作和多种持久化参考。宿主只依赖本线可解析的工件。原报价条件仅允许 UNLIMITED，Javalin 在下单事务内增加限量锁定和复核，金额计算、订单状态机及事件继续由上游执行。

## 7. 验证与其他样例

从仓库根目录执行。集成测试要求 Docker 可用，通过真实随机端口发起请求并检查持久化结果。

```bash
./mvnw -pl :ddd4j-javalin-sample-catalog -am -Pjavalin-integration-tests verify \
  -DskipTests=false -Dsurefire.skip=false -Dit.test=CatalogHttpIT -Dfailsafe.failIfNoSpecifiedTests=false
./mvnw -pl :ddd4j-javalin-sample-order-outbox -am -Pjavalin-integration-tests verify \
  -DskipTests=false -Dsurefire.skip=false -Dit.test=OrderOutboxInMemoryIT,OrderOutboxPostgresIT \
  -Dfailsafe.failIfNoSpecifiedTests=false
```

检查 [CatalogHttpIT](ddd4j-javalin-sample-catalog/src/test/java/io/ddd4j/javalin/sample/catalog/CatalogHttpIT.java) 和相应模块 `target/failsafe-reports`。`-Dfailsafe.failIfNoSpecifiedTests=false` 允许依赖模块不含指定测试，验收时仍须确认目标报告存在且无跳过、无失败。

`pom.xml` 默认聚合 6 个示例，包括 `catalog`、`auth-satoken`、`auth-security`、`auth-shiro`、`mybatis-testcontainers` 和 `order-outbox`。`rich-model`、`cqrs-person`、`mq-disruptor`、`mq-kafka`、`mq-rabbitmq` 是保留目录，未列入本线构建。各独立认证示例用于查看模块接线，端到端交易和会话验证见 `catalog`。

### 一组契约验证三种后端

按第 3 节构建当前分支的增强包后，在仓库根目录运行。第二个测试启动真实 Quarkus 子进程，不会自动跳过缺包情况。两个测试都使用 [同一个管理契约](ddd4j-javalin-sample-catalog/src/test/java/io/ddd4j/javalin/sample/catalog/CatalogHttpIT.java)，检查分页、批量改价回滚、旧价快照、并发下单、释放库存和逻辑删除。R2DBC 另有取消后重新加锁读原值的测试。

```bash
./mvnw -pl :ddd4j-javalin-sample-catalog -am -Pjavalin-integration-tests verify \
  -DskipTests=false -Dsurefire.skip=false -Dit.test=CatalogHttpIT,CatalogPanacheContract \
  -Dfailsafe.failIfNoSpecifiedTests=false
```

[CatalogPanacheContract](ddd4j-javalin-sample-catalog/src/test/java/io/ddd4j/javalin/sample/catalog/CatalogPanacheContract.java) 从当前模块的相邻目录启动增强包。它需要实际运行，单独执行默认 package 不会覆盖这个场景。单个测试宿主使用临时 MySQL 库，退出时终止增强进程并关闭容器。

### 上线前仍需核实的条件

这个示例在回环地址运行，自动为专用演示库建表。正式业务须接入受信租户与认证源，使用发布流程管理表结构，外置会话、密钥和幂等存储，按业务决定投影重建、限流和事件投递方式。库存按有效订单累加，在真实数据规模下需实测行锁竞争、聚合查询索引、连接上限和超时。跨节点压测、故障切换和目标环境发布验收均独立于这里的本机测试。

### MyBatis-Plus 用户示例

[MybatisTestcontainersApplication](ddd4j-javalin-sample-mybatis-testcontainers/src/main/java/io/ddd4j/javalin/sample/mybatistc/MybatisTestcontainersApplication.java) 把 `UserAccountRepository` 和 `SampleUserMapper` 配对交给宿主。仓储继承 `BaseRepositoryImpl`，无需为每个操作写 SQL 或手工传入 SqlSession。`SampleUser` 用于 HTTP，`UserAccount` 校验资料，`SampleUserPo` 负责数据库映射，`SampleUserQuery` 用同名字段筛选。

```bash
./mvnw -pl :ddd4j-javalin-sample-mybatis-testcontainers -am -Pjavalin-integration-tests verify \
  -DskipTests=false -Dsurefire.skip=false -Dit.test=MybatisTestcontainersIT -Dfailsafe.failIfNoSpecifiedTests=false
```

[MybatisTestcontainersIT](ddd4j-javalin-sample-mybatis-testcontainers/src/test/java/io/ddd4j/javalin/sample/mybatistc/MybatisTestcontainersIT.java) 自行启动临时 MySQL 与本机随机端口，结束后关闭。仅测试配置允许匿名请求，应用默认沿用宿主认证。调试时可在 `shouldPersistUsersAndApplyDeclaredQueryThroughRealHost` 中查看每个 HTTP 响应。

| 请求 | 验收结果 |
| --- | --- |
| `POST /users`，请求体 `{"username":"alice","email":"first@example.com"}` | 返回 201 和自增 id，空资料返回 400 |
| `GET /users/{id}` 与 `GET /users?username=alice` | 按 id 读回原值，按用户名查询仅包含 alice |
| `PUT /users/{id}`，提交新资料 | 更新邮箱后重新查询可见，正文指定其他 id 时拒绝写入 |
| `DELETE /users/{id}` | 返回 204，随后单查为 404，筛选结果为空数组 |

### 旧 Outbox 的兼容边界

3.0.x 同名工件已切换到商品交易模型。原 Outbox 仍需 `OrderApplicationService`、`InMemoryOrderAdapters` 及旧 JDBC 事务端口。它与新商品示例独立运行，不在同一个类路径混用两代业务实现。

- 仅旧模块在 `generate-sources` 阶段执行 [prepare_sources.py](ddd4j-javalin-sample-order-outbox/prepare_sources.py)，需要 Python 3.9 或更新版本。固定来源为上游 [86e9d755](https://github.com/ddd-4-java/ddd4j/tree/86e9d7552eb56587912921a2cdfc54e8971f3c20/ddd4j-samples) 的订单 domain、application、jdbc 与 local 四个模块。
- 构建优先读取同级 `../ddd4j` 的 Git 对象。缺失时在线构建会下载该提交的 GitHub 归档。离线构建需要本地已有该提交。只读取原始文件，不切换分支或安装旧版 Maven 快照。
- 校验 40 个文件的路径及内容摘要后，[order_javadocs.py](ddd4j-javalin-sample-order-outbox/order_javadocs.py) 在 `target/order-sources` 补齐 JDK 21 要求的说明和一个原本隐式的无参构造器。除文档和这个构造器外，声明与实现变化会使构建失败。升级时应同时核实归档摘要、方法兼容性、完整 Javadoc、内存和 PostgreSQL 发布重试测试。
