#!/usr/bin/env bash
# 只操作本次创建的临时 MySQL 容器。应用打包与演示运行分开，便于重复运行。
set -euo pipefail
cd "$(dirname "$0")"
entry="${1:-basic}"
port="${2:-7070}"
mode="${CATALOG_MODE:-plain}"
case "$entry" in
    plain|cqrs|shiro|satoken)
        mode="$entry"
        if [[ -n "${CATALOG_STORE:-}" ]]; then
            entry="$CATALOG_STORE"
        elif [[ "$entry" == plain ]]; then
            entry=jpa
        fi
        ;;
esac
case "$entry" in
    basic) main=BasicApplication ;;
    cqrs) main=CqrsApplication ;;
    satoken) main=SaTokenApplication ;;
    shiro) main=ShiroApplication ;;
    jpa) main=JpaApplication ;;
    mybatis) main=MybatisApplication ;;
    mybatisplus) main=MybatisPlusApplication ;;
    panache) main=PanacheApplication ;;
    r2dbc) main=R2dbcApplication ;;
    *) echo '入口须为 basic、cqrs、satoken、shiro、jpa、mybatis、mybatisplus、panache 或 r2dbc' >&2; exit 1 ;;
esac
case "$entry" in
    basic|cqrs|satoken|shiro) store=mybatisplus ;;
    *) store="$entry" ;;
esac
if [[ "${CATALOG_STORE:-$store}" != "$store" ]]; then
    echo 'CATALOG_STORE 与入口选择的持久化不符' >&2
    exit 1
fi
if [[ ! "$port" =~ ^[0-9]{1,5}$ ]] || ((10#$port > 65535)); then
    echo '端口须位于 0 到 65535' >&2
    exit 1
fi
export CATALOG_STORE="$store" CATALOG_MODE="$mode" CATALOG_PORT="$port"
module="ddd4j-javalin-sample-$entry"
target="$module/target"
panache="$target/quarkus-app/quarkus-run.jar"
if [[ "$store" == panache && ! -f "$panache" ]] ||
   [[ "$store" != panache && ( ! -f "$target/classes/io/ddd4j/javalin/sample/start/$main.class" || ! -d "$target/lib" ) ]]; then
    echo "请先在仓库根目录执行 ./mvnw -pl :$module -am package" >&2
    exit 1
fi
case "$mode" in
    plain|cqrs) ;;
    satoken|shiro)
        if [[ -z "${CATALOG_WRITER_PASSWORD:-}" ]]; then
            read -r -s -p '为 writer 设置临时口令  ' CATALOG_WRITER_PASSWORD
            printf '\n'
        fi
        if [[ -z "${CATALOG_READER_PASSWORD:-}" ]]; then
            read -r -s -p '为 reader 设置另一口令  ' CATALOG_READER_PASSWORD
            printf '\n'
        fi
        export CATALOG_WRITER_PASSWORD CATALOG_READER_PASSWORD
        ;;
    *) echo '模式须为 plain、cqrs、satoken 或 shiro' >&2; exit 1 ;;
esac

container=''
server=''
cleanup() {
    if [[ -n "$server" ]]; then
        kill -TERM "$server" 2>/dev/null || true
        wait "$server" 2>/dev/null || true
    fi
    if [[ -n "$container" ]]; then
        docker stop "$container" >/dev/null
    fi
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

export MYSQL_USER=catalog MYSQL_DATABASE=ddd4j_catalog
MYSQL_PASSWORD="$(openssl rand -hex 20)"
MYSQL_ROOT_PASSWORD="$(openssl rand -hex 24)"
export MYSQL_PASSWORD MYSQL_ROOT_PASSWORD
container="$(docker run --detach --rm --publish 127.0.0.1::3306 \
    --tmpfs /var/lib/mysql:rw,size=768m \
    --env MYSQL_DATABASE --env MYSQL_USER --env MYSQL_PASSWORD --env MYSQL_ROOT_PASSWORD mysql:8.0.36)"
unset MYSQL_ROOT_PASSWORD
mysql_port="$(docker port "$container" 3306/tcp)"
export CATALOG_JDBC_URL="jdbc:mysql://127.0.0.1:${mysql_port##*:}/ddd4j_catalog?allowPublicKeyRetrieval=true&useSSL=false"
export CATALOG_DB_USER="$MYSQL_USER" CATALOG_DB_PASSWORD="$MYSQL_PASSWORD"
unset MYSQL_PASSWORD

echo '等待本次演示的 MySQL 就绪'
for ((attempt=1; attempt<=90; attempt++)); do
    if docker exec "$container" sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --protocol=tcp -h127.0.0.1 -u"$MYSQL_USER" "$MYSQL_DATABASE" -e "SELECT 1"' >/dev/null 2>&1; then
        if [[ "$CATALOG_STORE" == panache ]]; then
            java -jar "$panache" &
        else
            java -cp "$target/classes:$target/lib/*" "io.ddd4j.javalin.sample.start.$main" "$port" &
        fi
        server=$!
        wait "$server"
        server=''
        exit 0
    fi
    sleep 1
done
echo '临时数据库未就绪，已中止演示' >&2
exit 1
