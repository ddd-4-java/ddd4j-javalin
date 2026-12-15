#!/usr/bin/env bash
# 只操作本次创建的临时 MySQL 容器。应用打包与演示运行分开，便于重复运行。
set -euo pipefail
cd "$(dirname "$0")"
mode="${1:-plain}"
port="${2:-7070}"
if [[ ! -f target/classes/io/ddd4j/javalin/sample/catalog/CatalogApplication.class || ! -d target/lib ]]; then
    echo '请先在仓库根目录执行 ./mvnw -pl :ddd4j-javalin-sample-catalog -am package' >&2
    exit 1
fi
export CATALOG_STORE="${CATALOG_STORE:-jpa}" CATALOG_MODE="$mode" CATALOG_PORT="$port"
panache=../ddd4j-javalin-sample-panache/target/quarkus-app/quarkus-run.jar
case "$CATALOG_STORE" in
    jpa|r2dbc) ;;
    panache)
        if [[ ! -f "$panache" ]]; then
            echo '请先按示例说明构建 Quarkus 增强应用' >&2
            exit 1
        fi
        ;;
    *) echo 'CATALOG_STORE 必须为 jpa、panache 或 r2dbc' >&2; exit 1 ;;
esac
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
            java -cp 'target/classes:target/lib/*' io.ddd4j.javalin.sample.catalog.CatalogApplication "$mode" "$port" &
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
