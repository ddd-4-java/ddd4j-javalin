package io.ddd4j.javalin.data.datascope;

import com.google.inject.AbstractModule;
import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.google.inject.name.Names;
import io.ddd4j.data.datascope.DataScopeProvider;
import io.ddd4j.data.datascope.RequiresDataPermissionsValidator;

import java.util.Objects;

/**
 * 将数据权限策略及对应校验器暴露给 Javalin 应用。
 */
public class Ddd4jDataScopeJavalinModule extends AbstractModule {

    /** 认证模块提供默认数据权限策略时使用的 Guice 绑定名。 */
    public static final String AUTHENTICATED_POLICY = "ddd4j.authenticatedDataScopeProvider";

    private final DataScopeProvider provider;

    /**
     * 创建默认模块，优先使用认证模块的策略，未装配时拒绝访问。
     */
    public Ddd4jDataScopeJavalinModule() {
        this.provider = null;
    }

    /**
     * 使用指定数据权限提供方创建模块。
     *
     * @param provider 数据权限提供方，通常为租户感知实现，不允许为 {@code null}
     * @throws NullPointerException 当 {@code provider} 为 {@code null} 时抛出
     */
    public Ddd4jDataScopeJavalinModule(DataScopeProvider provider) {
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
    }

    @Provides
    @Singleton
    DataScopeProvider dataScopeProvider(Injector injector) {
        if (Objects.nonNull(provider)) {
            return provider;
        }
        Binding<DataScopeProvider> policy = injector.getExistingBinding(
                Key.get(DataScopeProvider.class, Names.named(AUTHENTICATED_POLICY)));
        return Objects.nonNull(policy) ? policy.getProvider().get() : (dataType, data) -> false;
    }

    @Provides
    RequiresDataPermissionsValidator requiresDataPermissionsValidator(DataScopeProvider policy) {
        return new RequiresDataPermissionsValidator(policy);
    }
}
