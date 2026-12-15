package io.ddd4j.javalin.auth;

import com.google.inject.AbstractModule;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.core.util.SubjectKit;
import io.ddd4j.guice.Ddd4jGuiceRuntime;
import lombok.extern.slf4j.Slf4j;

import java.util.Objects;

/**
 * ddd4j-javalin-auth 各认证整合模块（license / satoken / security / shiro）的
 * 共享 Guice Module 骨架（模板方法模式）。
 *
 * <p>统一 {@code configure()} 流程，抽取四个模块真正的重复逻辑：
 * <ol>
 *   <li><b>子模块自有装配</b>：{@link #configureModule()} 钩子——绑定模块 Properties
 *       （如 license 的 {@code LicenseProperties}）或 broker 特定组件
 *       （如 sa-token 的注解处理器）</li>
 *   <li><b>SubjectProvider 注册</b>：子类通过 {@link #subjectProvider()} 提供实例
 *       （返回 {@code null} 表示本模块不注册，如 license），基类负责
 *       绑定单例。完整运行时使用可撤销的 SPI 注册，独立使用才写入 {@link SubjectKit} 的静态回退。</li>
 * </ol>
 *
 * <p>各认证框架的静态异常处理器（{@code registerExceptionHandler(Javalin)}）因异常类型
 * 与响应码各不相同，属 broker 特定逻辑，不下沉到基类。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@Slf4j
public abstract class AbstractAuthJavalinModule extends AbstractModule {

    /**
     * 构造认证整合模块骨架。
     */
    protected AbstractAuthJavalinModule() {
    }

    /**
     * 模板方法：固定装配顺序——先子模块自有装配，再共享 SubjectProvider 注册。
     * 声明为 {@code final}，防止子类绕过骨架导致 SubjectKit 注册行为漂移。
     */
    @Override
    protected final void configure() {
        // 1. 子模块自有装配（Properties 绑定、broker 特定组件等）
        configureModule();
        // 2. 注册主体提供器
        registerSubjectProvider();
    }

    /**
     * 子模块自有装配钩子：绑定模块 Properties 或 broker 特定组件。
     * 默认空实现，按需覆写。
     */
    protected void configureModule() {
    }

    /**
     * SubjectProvider 工厂钩子：返回本模块要注册的 {@link SubjectProvider} 实例；
     * 返回 {@code null} 表示本模块不注册（如 license 模块仅提供 LicenseVerify）。
     *
     * @return 本模块要注册的 SubjectProvider，或 {@code null} 表示不注册
     */
    protected SubjectProvider subjectProvider() {
        return null;
    }

    /**
     * 宿主内的 SubjectKit 优先读取运行时注册的 SPI，避免停服后仍能使用过期的提供器。
     */
    private void registerSubjectProvider() {
        SubjectProvider provider = subjectProvider();
        if (Objects.isNull(provider)) {
            return;
        }
        bind(SubjectProvider.class).toInstance(provider);
        // 所有模块完成配置后再判断，避免受 Guice 安装顺序影响。
        requestInjection(new Object() {
            @Inject
            void registerStandalone(Injector injector) {
                if (Objects.isNull(injector.getExistingBinding(Key.get(Ddd4jGuiceRuntime.class)))) {
                    SubjectKit.register(provider);
                    log.debug("Registered standalone SubjectProvider {}", provider.getClass().getSimpleName());
                }
            }
        });
    }
}
