package io.ddd4j.javalin.sample.mybatistc;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户表的 MyBatis-Plus Mapper。表结构由测试容器示例提供。
 */
@Mapper
public interface SampleUserMapper extends BaseMapper<SampleUserPo> {
}
