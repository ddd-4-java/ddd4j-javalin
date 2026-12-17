package io.ddd4j.javalin.sample.mybatistc;

import io.ddd4j.core.ddd.model.AggregateRoot;
import io.ddd4j.kit.lang.StrKit;
import lombok.Getter;
import lombok.Setter;

/** 用户聚合。框架用同名属性恢复持久化快照，业务变更经由资料更新方法。 */
@Getter
@Setter
public final class UserAccount extends AggregateRoot<Long> {
    private static final long serialVersionUID = 1L;
    /** 数据库生成的主键。 */
    private Long id;
    /** 用户名。 */
    private String username;
    /** 联系邮箱。 */
    private String email;

    /** 创建尚未持久化的用户或供仓储恢复用户。 */
    public UserAccount() {
    }

    @Override
    public Long id() {
        return id;
    }

    /**
     * 校验并替换用户资料。主键由数据库或已加载的聚合决定。
     *
     * @param name 用户名
     * @param address 联系邮箱
     * @throws IllegalArgumentException 资料不完整或超过用户表字段上限
     */
    public void changeProfile(String name, String address) {
        if (StrKit.isBlank(name) || StrKit.isBlank(address) || name.length() > 100 || address.length() > 100) {
            throw new IllegalArgumentException("用户名和联系邮箱必填且各不超过 100 个字符");
        }
        username = name;
        email = address;
    }
}
