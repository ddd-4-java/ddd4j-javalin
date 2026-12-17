package io.ddd4j.javalin.validation;

import com.google.inject.AbstractModule;
import io.github.easy4j.validation.provider.FileContentCheckProvider;
import io.github.easy4j.validation.provider.FileContentCheckStrategy;
import io.github.easy4j.validation.file.FileValidationService;
import io.github.easy4j.validation.file.TikaFileTypeDetector;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Javalin 文件校验能力的 Guice 装配模块。
 */
public final class Ddd4jValidationJavalinModule extends AbstractModule {

    private final List<FileContentCheckProvider> contentCheckProviders;

    /**
     * 以空的内容检测提供者集合构造模块（仅启用 Office 类型探测）。
     */
    public Ddd4jValidationJavalinModule() {
        this(Collections.emptyList());
    }

    /**
     * 以指定的内容检测提供者集合构造模块。
     *
     * @param contentCheckProviders 内容检测提供者集合，{@code null} 时按空集合处理
     */
    public Ddd4jValidationJavalinModule(Collection<FileContentCheckProvider> contentCheckProviders) {
        this.contentCheckProviders = Objects.isNull(contentCheckProviders)
                ? Collections.emptyList()
                : List.copyOf(contentCheckProviders);
    }

    @Override
    protected void configure() {
        FileValidationService validationService = new FileValidationService(
                new TikaFileTypeDetector(), new FileContentCheckStrategy(contentCheckProviders), (file, type) -> true);
        bind(FileValidationService.class).toInstance(validationService);
        bind(JavalinFileValidator.class);
    }
}
