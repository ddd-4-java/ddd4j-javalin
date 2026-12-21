/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.web;

import com.github.dozermapper.core.Mapper;
import org.springframework.beans.factory.annotation.Autowired;

/** 为控制器提供对象映射器。 */
public abstract class BaseMapperController extends BaseController {

    @Autowired
    private Mapper beanMapper;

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

}
