# Javalin 商品交易示例

先用一个进程完成商品建档、下单和履约，再换持久化入口重复同一组请求。每个运行包只包含一种商品和订单仓储。首次阅读建议从 [CatalogApplication](ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java)、[JavalinCatalogRoutes](ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/javalin/JavalinCatalogRoutes.java) 和 [CatalogService](ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java) 开始。

| 模式 | 交易入口 | 租户来源 | 观察重点 |
| --- | --- | --- | --- |
| `plain` | `CatalogApi` | 单个 `X-Tenant-Id` | 商品与 SKU 同一事务、金额使用分、支付重试、取消与履约 |
| `cqrs` | `CatalogCqrs` 加 `JavalinCommandBus` | 单个 `X-Tenant-Id` | 写模型提交后显式重建投影，查询只读取投影 |
| `satoken` | `CatalogApi` 加 `Ddd4jSaTokenJavalinModule(true)` | Sa-Token 会话的 `AuthPrincipal` | 请求过滤器绑定身份、权限检查、退出撤销 |
| `shiro` | `CatalogApi` 加 `Ddd4jShiroJavalinModule` | Shiro 会话的 `AuthPrincipal` | 每请求绑定主体并在 `finally` 恢复原线程状态 |

四种模式都只监听 `127.0.0.1`。前两种显式信任演示请求头，仅用于本地教学。后两种使用临时演示账号与本机内存会话，重启后要重新登录。请勿将示例账户源、请求头信任策略或自动建表配置用于生产。

## 1. 启动

从 `ddd4j-javalin` 根目录执行。使用 JDK 21、仓库的 Maven 4 Wrapper、能解析 DDD4J 3.0.x SNAPSHOT 的 Maven 配置、本地 Docker 和 OpenSSL。

```bash
demo=ddd4j-javalin-samples
./mvnw -pl :ddd4j-javalin-sample-basic -am clean package -DskipTests=false -Dsurefire.skip=false
bash "$demo/run-local.sh" basic 7070
```

[run-local.sh](run-local.sh) 只在本机启动一次性 `mysql:8.0.36`。数据库凭据随机生成，数据目录使用上限 768 MiB 的内存盘。脚本等待数据库能执行查询再启动应用。按 Ctrl+C 关闭进程并移除本次容器。认证模式会要求输入两个不同的临时口令。不要开启 Shell 命令跟踪。

`basic`、`cqrs`、`satoken`、`shiro` 四个入口都选用 MyBatis-Plus。要运行后两节，先把对应模块一并打包。

```bash
./mvnw -pl :ddd4j-javalin-sample-cqrs,:ddd4j-javalin-sample-satoken,:ddd4j-javalin-sample-shiro -am package
```

若要观察重启后重建投影，单独注入一次性演示库的 `CATALOG_JDBC_URL`、`CATALOG_DB_USER` 和 `CATALOG_DB_PASSWORD`，再直接运行启动类。仅允许本机 MySQL 库 `ddd4j_catalog`，启动时会建立缺少的表。禁止连接业务数据库。口令由环境注入，认证模式还需 `CATALOG_WRITER_PASSWORD` 和 `CATALOG_READER_PASSWORD`。

```bash
demo=ddd4j-javalin-samples
target="$demo/ddd4j-javalin-sample-cqrs/target"
java -cp "$target/classes:$target/lib/*" io.ddd4j.javalin.sample.start.CqrsApplication 7070
```

## 2. 普通交易

另开终端执行。`/health/liveness` 表明进程存活，`/health/readiness` 检查同步连接可用性或执行响应式查询，返回 200 或 503。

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

## 3. 独立运行五种持久化

每次选一个 `store`，停止前一进程后再切换。普通入口使用 `target/classes` 和 `target/lib/*`。Panache 入口由 Quarkus 在打包时增强，启动脚本执行 `target/quarkus-app/quarkus-run.jar`。两类包都使用 Javalin 提供 HTTP 服务。

```bash
demo=ddd4j-javalin-samples
store=jpa   # 也可选 mybatis、mybatisplus、panache、r2dbc
./mvnw -pl ":ddd4j-javalin-sample-$store" -am clean package -DskipTests=false -Dsurefire.skip=false
bash "$demo/run-local.sh" "$store" 7070
```

| 入口 | 交易会话 | 跟读重点 |
| --- | --- | --- |
| `mybatis` | [MybatisTradeSession](ddd4j-javalin-sample-infrastructure-mybatis/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatis/MybatisTradeSession.java) | 从接口到 Mapper，商品主行、规格及订单明细在同一会话提交 |
| `mybatisplus` | [MybatisPlusTradeSession](ddd4j-javalin-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatisplus/MybatisPlusTradeSession.java) | 通过租户绑定的仓储执行聚合写入，批量改价只更新变化的规格 |
| `jpa` | [JpaTradeSession](ddd4j-javalin-sample-infrastructure-jpa/src/main/java/io/ddd4j/javalin/sample/infrastructure/jpa/JpaTradeSession.java) | Hibernate 实体映射、悲观锁、事务内回滚与资源关闭 |
| `panache` | [PanacheTradeSession](ddd4j-javalin-sample-infrastructure-panache/src/main/java/io/ddd4j/javalin/sample/infrastructure/panache/PanacheTradeSession.java) | Quarkus CDI 和 JTA，增强后的仓储负责商品与订单，宿主校验数据源一致性 |
| `r2dbc` | [R2dbcTradeSession](ddd4j-javalin-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/javalin/sample/infrastructure/r2dbc/R2dbcTradeSession.java) | 每次订阅绑定响应式事务，取消回滚并释放行锁，Javalin 异步写回 |

五种入口默认走普通交易。可以用 `CATALOG_MODE=cqrs bash "$demo/run-local.sh" jpa 7070` 组合模式和引擎。也可沿用 `CATALOG_STORE=jpa bash "$demo/run-local.sh" plain 7070` 的参数形式。不要同时指定不一致的入口和存储。打包时使用 `clean` 可清除旧依赖，防止残留的 SPI 文件被加载。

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
- [GoodsSpu](ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java) 负责改价及库存模式，[GoodsSkuOffer](ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSkuOffer.java) 在订单写入前累计同一 SKU 的所有行。下单先按规格编码排序去重后锁定报价，保留请求中各明细的原有行号。限量下单在事务内读取有效订单占用后检查余量。并发争最后两份时只能提交一笔。若上限低于已占用数量，设置库存也会返回 409。
- 新增规格时，单次请求内部的重复编码返回 400，与现有商品规格冲突返回 409。订单按首次支付的幂等键和金额核对，履约后重试仍返回原确认回执，换键或改金额返回 409。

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

## 6. 从请求跟到事务

```mermaid
flowchart TD
    A[独立启动模块] --> B[bootstrap 装配 Javalin 和认证]
    B --> C[adapter-http 检查租户、权限和请求]
    C --> D[app 命令或查询]
    D --> E[domain 聚合与仓储接口]
    E --> F{运行包选定的仓储}
    F --> G[MyBatis / MyBatis-Plus / JPA / Panache]
    F --> H[R2DBC]
    G --> I{事务结果}
    H --> I
    I -->|成功| J[提交后发布领域事件并响应]
    I -->|异常或取消| K[回滚并释放连接]
```

本仓从 DDD4J 2.0.x 当前工作区复制了 12 个共享模块，前缀改为 `ddd4j-javalin-sample-`，包改为 `io.ddd4j.javalin.sample`。应用和测试在本仓独立编译。只保留 Javalin 需要的 Web 适配和认证装配，原项目的 Spring、JAX-RS、Micronaut、Vert.x、Servlet 测试服务器及外部消息服务联调留在上游。原有独立 Outbox 示例的来源见文末。

| 改动目标 | 模块和阅读位置 |
| --- | --- |
| 加一个请求或响应字段 | `client` 中的 [CreateGoodsSpuCmd](ddd4j-javalin-sample-client/src/main/java/io/ddd4j/javalin/sample/client/command/CreateGoodsSpuCmd.java)、[StockVO](ddd4j-javalin-sample-client/src/main/java/io/ddd4j/javalin/sample/client/vo/StockVO.java) 与 `adapter-http` 中的 [CatalogResponse](ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/response/CatalogResponse.java) |
| 新增业务规则 | `domain` 中的 [GoodsSpu](ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java)、[TradeOrder](ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/trade/model/TradeOrder.java) 与 `app` 中的 [CatalogService](ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java)、[ReactiveCatalogService](ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/ReactiveCatalogService.java) |
| 修改存储或事务策略 | `infrastructure-common` 中的 [CatalogDatabase](ddd4j-javalin-sample-infrastructure-common/src/main/java/io/ddd4j/javalin/sample/infrastructure/CatalogDatabase.java)、[CatalogSchema](ddd4j-javalin-sample-infrastructure-common/src/main/java/io/ddd4j/javalin/sample/infrastructure/CatalogSchema.java) 及第 3 节五个 `infrastructure-*` 模块 |
| 接入启动生命周期 | `bootstrap` 中的 [CatalogRuntime](ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogRuntime.java)、[ReactiveCatalogRuntime](ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/ReactiveCatalogRuntime.java)、[CatalogApplication](ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java) |
| 增加跨引擎回归断言 | `testkit` 中的 [CatalogScenarios](ddd4j-javalin-sample-testkit/src/main/java/io/ddd4j/javalin/sample/testkit/CatalogScenarios.java)，以及 `bootstrap` 的 [CatalogHttpIT](ddd4j-javalin-sample-bootstrap/src/test/java/io/ddd4j/javalin/sample/bootstrap/CatalogHttpIT.java) |

| 维护线 | JDK / Maven | DDD4J | Quarkus | 适配点 |
| --- | --- | --- | --- | --- |
| 6.7.x | 17 / 3 | 1.0.x | 1.13.7.Final | Javalin 6 路由，JPA 和 Panache 使用 javax，增强器使用 Jandex 2。MyBatis-Plus 锁定子行后按主键排序以兼容 JSqlParser 4.9 |
| 7.1.x | 17 / 3 | 2.0.x | 3.40.1.2 | Javalin 7 路由和 Jakarta，Panache 使用本平台 ORM 与 Persistence API |
| 7.2.x | 21 / 4 | 3.0.x | 3.38.2 | Maven 4 父坐标推断，集成事件使用 Jackson 3，交易 HTTP 保持兼容 |

## 7. 运行验证

默认构建包含 26 个示例模块。除了上述 12 个共享模块和 9 个入口，还包括三个独立认证示例、MyBatis-Plus 用户示例和订单 Outbox。目录中保留的 `cqrs-person`、`rich-model`、`mq-disruptor`、`mq-kafka` 和 `mq-rabbitmq` 未列入本线 [聚合 POM](pom.xml)，以下命令不验证这五个历史项目。

只打包不会执行 Failsafe。下面的命令从根目录运行全部默认模块的单元测试，并指定交易集成测试。先清理旧报告，再检查各运行包的仓储依赖、SPI 数量和未跳过的子进程测试。测试期间保持 Docker 可用。

```bash
./mvnw clean verify -Pjavalin-integration-tests -DskipTests=false -Dsurefire.skip=false \
  -Dit.test=CatalogHttpIT,CatalogHostIT -Dfailsafe.failIfNoSpecifiedTests=false
python3 -B scripts/verify-catalog-samples.py --reports
```

九个 `CatalogHostIT` 各自启动一次性 MySQL 和独立 JVM。五种持久化及 `basic` 运行相同的商品、库存、交易断言。`cqrs` 检查重建前后的可见性，`satoken` 和 `shiro` 检查登录、只读权限、订单支付和注销。若进程无法启动，先看该入口的 `target/catalog-host.log` 和 `target/failsafe-reports`。分享日志前请先脱敏。`CatalogHttpIT` 补充失败恢复、真实就绪探针、重复支付事件数、投影重建和响应式取消回滚。

本地有三条维护线时，可从仓库根目录执行以下命令。它检查 client、domain、app、testkit、通用持久化、MyBatis、R2DBC 的共享源码及全部交易测试。JPA、Panache、MyBatis-Plus、HTTP 路由和宿主存在版本适配，需结合各线运行包验证。

```bash
python3 -B scripts/verify-catalog-samples.py --compare feature/6.7.x --compare feature/7.1.x --compare feature/7.2.x
```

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
