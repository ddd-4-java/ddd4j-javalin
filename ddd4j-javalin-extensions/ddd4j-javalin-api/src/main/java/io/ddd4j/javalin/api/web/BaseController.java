/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.web;

import io.ddd4j.javalin.api.ApiRestResponse;
import io.ddd4j.javalin.api.exception.PayloadExceptionEvent;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.biz.context.NestedMessageSource;
import org.springframework.context.*;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.util.StringValueResolver;

/** 为控制器提供响应构造、事件发布和消息解析能力。 */
public class BaseController implements ApplicationEventPublisherAware, ApplicationContextAware, EmbeddedValueResolverAware {

    /** 成功响应状态。 */
    protected static final String STATUS_SUCCESS = "success";
    /** 失败响应状态。 */
    protected static final String STATUS_FAIL = "fail";
    /** 异常响应状态。 */
    protected static final String STATUS_ERROR = "error";

    private StringValueResolver valueResolver;
    private ApplicationEventPublisher eventPublisher;
    private ApplicationContext context;
    @Autowired
    private NestedMessageSource messageSource;

    /**
     * 统一处理异常，并抛出异常事件方便进行统一的日志实现
     * @param source 异常事件来源
     * @param ex 捕获的异常
     */
    protected void logException(Object source, Exception ex) {
        getEventPublisher().publishEvent(new PayloadExceptionEvent(source, ex));
    }

    /**
     * 获取国际化信息
     *
     * @param key  国际化Key
     * @param args 参数
     * @return 国际化字符串
     */
    protected String getMessage(String key, Object... args) {
        return getMessageSource().getMessage(key, args, LocaleContextHolder.getLocale());
    }

    /**
     * 构造成功响应。
     * @param <T> 响应数据类型
     * @param key 国际化消息键
     * @param args 消息占位符参数
     * @return 成功响应
     */
    protected <T> ApiRestResponse<T> success(String key, Object... args) {
        return ApiRestResponse.success(getMessage(key, args));
    }

    /**
     * 构造业务失败响应。
     * @param <T> 响应数据类型
     * @param key 国际化消息键
     * @param args 消息占位符参数
     * @return 业务失败响应
     */
    protected <T> ApiRestResponse<T> fail(String key, Object... args) {
        return ApiRestResponse.fail(getMessage(key, args));
    }

    /**
     * 构造错误响应。
     * @param <T> 响应数据类型
     * @param key 国际化消息键
     * @param args 消息占位符参数
     * @return 错误响应
     */
    protected <T> ApiRestResponse<T> error(String key, Object... args) {
        return ApiRestResponse.error(getMessage(key, args));
    }

    /**
     * 返回占位符解析器。
     * @return 占位符解析器
     */
    public StringValueResolver getValueResolver() {
        return valueResolver;
    }

    /**
     * 设置占位符解析器。
     * @param valueResolver 占位符解析器
     */
    public void setValueResolver(StringValueResolver valueResolver) {
        this.valueResolver = valueResolver;
    }

    /**
     * 返回应用事件发布器。
     * @return 应用事件发布器
     */
    public ApplicationEventPublisher getEventPublisher() {
        return eventPublisher;
    }

    /**
     * 设置应用事件发布器。
     * @param eventPublisher 应用事件发布器
     */
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    /**
     * 返回应用上下文。
     * @return 应用上下文
     */
    public ApplicationContext getContext() {
        return context;
    }

    /**
     * 设置应用上下文。
     * @param context 应用上下文
     */
    public void setContext(ApplicationContext context) {
        this.context = context;
    }

    /**
     * 返回控制器的国际化消息源。
     * @return 控制器的国际化消息源
     */
    public NestedMessageSource getMessageSource() {
        return messageSource;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.context = applicationContext;
    }

    @Override
    public void setApplicationEventPublisher(ApplicationEventPublisher applicationEventPublisher) {
        this.eventPublisher = applicationEventPublisher;
    }

    @Override
    public void setEmbeddedValueResolver(StringValueResolver resolver) {
        this.valueResolver = resolver;
    }

}
