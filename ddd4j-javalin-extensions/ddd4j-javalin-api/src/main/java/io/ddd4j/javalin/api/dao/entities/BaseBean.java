package io.ddd4j.javalin.api.dao.entities;

import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.apache.commons.lang3.builder.ToStringBuilder;

import java.io.Serializable;

/** 支持浅复制的基础对象。 */
@SuppressWarnings("serial")
public abstract class BaseBean implements Cloneable, Serializable {

    @Override
    public int hashCode() {
        return HashCodeBuilder.reflectionHashCode(this);
    }

    @Override
    public boolean equals(Object obj) {
        return EqualsBuilder.reflectionEquals(this, obj);
    }

    @Override
    public String toString() {
        return ToStringBuilder.reflectionToString(this);
    }

    /**
     * 返回与原对象共享引用字段的浅副本。
     * @param <T> 元素类型
     * @return 与原对象共享引用字段的浅副本
     */
    @SuppressWarnings("unchecked")
    public <T extends BaseBean> T shallowClone() {
        try {
            return (T) clone();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

}
