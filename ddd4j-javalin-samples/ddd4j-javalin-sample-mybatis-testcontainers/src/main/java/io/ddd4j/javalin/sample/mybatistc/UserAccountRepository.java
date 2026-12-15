package io.ddd4j.javalin.sample.mybatistc;

import io.ddd4j.data.mybatisplus.repository.impl.BaseRepositoryImpl;

/** 同名字段使用框架默认映射，复用按主键写入、查询、删除和条件查询。 */
public final class UserAccountRepository extends BaseRepositoryImpl<
        SampleUserMapper, UserAccount, SampleUserPo, SampleUserQuery, Long> {

    /** 由 Javalin 宿主创建并在启动阶段注入 Mapper。 */
    public UserAccountRepository() {
    }
}
