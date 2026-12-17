package com.github.dockerjava.zerodep;

import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import com.github.dockerjava.transport.DockerHttpClient;
import com.github.dockerjava.transport.SSLConfig;

import java.io.IOException;
import java.net.URI;

/**
 * Testcontainers 1.x 的测试专用二进制兼容入口。
 * DockerClientProviderStrategy 直接引用这个类名以及 Builder.build 的具体返回类型。
 * 只提供该调用路径，连接、TLS 和请求均由 docker-java 官方非内嵌传输实现处理。
 * 上游支持注入传输时应移除本模块。禁止与原 zerodep JAR 同时加载。
 */
public final class ZerodepDockerHttpClient implements DockerHttpClient {

    private final DockerHttpClient client;

    private ZerodepDockerHttpClient(DockerHttpClient client) {
        this.client = client;
    }

    @Override
    public Response execute(Request request) {
        return client.execute(request);
    }

    @Override
    public void close() throws IOException {
        client.close();
    }

    /** 保留 Testcontainers 创建传输时使用的方法描述符。 */
    public static final class Builder {
        private final ApacheDockerHttpClient.Builder delegate = new ApacheDockerHttpClient.Builder();

        /** 创建独立的 Docker HTTP 配置。 */
        public Builder() {
        }

        /**
         * 设置 Docker 端点。
         * @param uri 由 Testcontainers 解析的 Docker 地址
         * @return 当前构造器
         */
        public Builder dockerHost(URI uri) {
            delegate.dockerHost(uri);
            return this;
        }

        /**
         * 传递 Docker 守护进程的 TLS 配置。
         * @param config 客户端配置，未使用 TLS 时可为空
         * @return 当前构造器
         */
        public Builder sslConfig(SSLConfig config) {
            delegate.sslConfig(config);
            return this;
        }

        /**
         * 创建非内嵌 HTTP 传输。
         * @return 由调用方关闭的客户端
         */
        public ZerodepDockerHttpClient build() {
            return new ZerodepDockerHttpClient(delegate.build());
        }
    }
}
