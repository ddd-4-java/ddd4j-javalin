/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.service;

import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.toolkit.SqlHelper;
import com.github.dozermapper.core.Mapper;
import io.ddd4j.javalin.api.dao.BaseMapper;
import io.ddd4j.javalin.api.dao.entities.PaginationEntity;
import io.ddd4j.javalin.api.dao.entities.PairModel;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.biz.context.NestedMessageSource;
import org.springframework.biz.web.servlet.support.RequestContextUtils;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringValueResolver;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 通用Service实现，daoBase自动注入，不能存在多个实例
 *
 * @param <M> {@link BaseMapper} 实现
 * @param <T> {@link IBaseService} 持有的实体对象
 * @author <a href="https://github.com/wandl">wandl</a>
 */
public class BaseServiceImpl<M extends BaseMapper<T>, T> extends ServiceImpl<M, T> implements InitializingBean,
        ApplicationEventPublisherAware, ApplicationContextAware, EmbeddedValueResolverAware, IBaseService<T> {

    /**
     * 核心缓存名称
     */
    protected static final String DEFAULT_CACHE = "defaultCache";
    /** 缓存名称。 */
    protected String cacheName = DEFAULT_CACHE;

    private StringValueResolver valueResolver;
    private ApplicationEventPublisher eventPublisher;
    private ApplicationContext context;

    /** 国际化消息源。 */
    @Autowired
    protected NestedMessageSource messageSource;
    /** 缓存管理器。 */
    @Autowired(required = false)
    protected CacheManager cacheManager;
    /** 对象映射器。 */
    @Autowired
    protected Mapper beanMapper;

    @Override
    public void afterPropertiesSet() throws Exception {
    }

    /**
     * 获取国际化信息
     *
     * @param key  国际化Key
     * @param args 参数
     * @return 国际化字符串
     */
    protected String getMessage(String key, Object... args) {
        //两个方法在没有使用JSF的项目中是没有区别的
        RequestAttributes requestAttributes = RequestContextHolder.currentRequestAttributes();
        //				                      RequestContextHolder.getRequestAttributes();
        HttpServletRequest request = ((ServletRequestAttributes) requestAttributes).getRequest();
        //HttpServletResponse response = ((ServletRequestAttributes)requestAttributes).getResponse();
        return getMessageSource().getMessage(key, args, RequestContextUtils.getLocale(request));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setStatus(Serializable id, Serializable status) {
        return SqlHelper.retBool(getBaseMapper().setStatus(id, status));
    }

    /**
     * 分页查询
     *
     * @param model 分页查询条件
     * @return 当前页的查询结果
     */
    @Override
    public Page<T> getPagedList(PaginationEntity<T> model) {

        Page<T> page = new Page<T>(model.getPageNo(), model.getLimit());
        if (!CollectionUtils.isEmpty(model.getOrders())) {
            for (OrderItem orderBy : model.getOrders()) {
                page.addOrder(orderBy);
            }
        }
        List<T> records = getBaseMapper().getPagedList(page, model);
        page.setRecords(records);

        return page;
    }

    /**
     * 分页查询
     */
    @Override
    public Page<T> getPagedList(Page<T> page, PaginationEntity<T> model) {

        List<T> records = getBaseMapper().getPagedList(page, model);
        page.setRecords(records);

        return page;
    }

    /**
     * 无分页查询
     *
     * @param t 查询条件实体
     * @return 匹配条件的全部实体
     */
    @Override
    public List<T> getEntityList(T t) {
        return getBaseMapper().getEntityList(t);
    }

    /**
     * 统计记录数
     *
     * @param t 查询条件实体
     * @return 满足查询条件的记录数
     */
    @Override
    public Long getCount(T t) {
        return getBaseMapper().getCount(t);
    }

    @Override
    public Long getCountByUid(Serializable uid) {
        return getBaseMapper().getCountByUid(uid);
    }

    @Override
    public Long getCountByCode(String code, Object origin) {
        return getBaseMapper().getCountByCode(code, origin);
    }

    @Override
    public Long getCountByName(String name, Object origin) {
        return getBaseMapper().getCountByName(name, origin);
    }

    @Override
    public Long getCountByParent(Object parent) {
        return getBaseMapper().getCountByParent(parent);
    }


    @Override
    public String getValue(String key) {
        return getBaseMapper().getValue(key);
    }

    @Override
    public Map<String, String> getValues(String key) {
        return getBaseMapper().getValues(key);
    }

    @Override
    public Map<String, List<PairModel>> getPairValues(String[] keyArr) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public List<PairModel> getPairValues(String key) {
        return getBaseMapper().getPairValues(key);
    }

    @Override
    public List<PairModel> getPairList() {
        return getBaseMapper().getPairList();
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
     * 返回国际化消息源。
     * @return 国际化消息源
     */
    public MessageSource getMessageSource() {
        return messageSource;
    }

    /**
     * 返回缓存管理器。
     * @return 缓存管理器
     */
    public CacheManager getCacheManager() {
        return cacheManager;
    }

    /**
     * 设置缓存管理器。
     * @param cacheManager 缓存管理器
     */
    public void setCacheManager(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    /**
     * 返回缓存名称。
     * @return 缓存名称
     */
    public String getCacheName() {
        return cacheName == null ? DEFAULT_CACHE : cacheName;
    }

    /**
     * 设置缓存名称。
     * @param cacheName 缓存名称
     */
    public void setCacheName(String cacheName) {
        this.cacheName = cacheName;
    }

    /**
     * 返回按当前名称取得的缓存。
     * @return 按当前名称取得的缓存
     */
    public Cache getCache() {
        return getCacheManager().getCache(getCacheName());
    }

    /**
     * 返回对象映射器。
     * @return 对象映射器
     */
    public Mapper getBeanMapper() {
        return beanMapper;
    }

    /**
     * 设置对象映射器。
     * @param beanMapper 对象映射器
     */
    public void setBeanMapper(Mapper beanMapper) {
        this.beanMapper = beanMapper;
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
