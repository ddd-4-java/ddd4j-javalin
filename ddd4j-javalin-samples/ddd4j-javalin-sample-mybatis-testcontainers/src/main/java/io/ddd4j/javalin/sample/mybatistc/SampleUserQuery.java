package io.ddd4j.javalin.sample.mybatistc;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.ddd4j.core.cqrs.query.Query;
import lombok.Getter;

import java.util.Objects;

/**
 * 用与持久化字段同名的属性声明筛选条件。JSON 只暴露用户名。
 */
@JsonAutoDetect(getterVisibility = JsonAutoDetect.Visibility.NONE, isGetterVisibility = JsonAutoDetect.Visibility.NONE,
        setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class SampleUserQuery extends Query<UserAccount> {

    private static final long serialVersionUID = 0L;

    /** 按用户名精确筛选。 */
    @Getter
    private final String username;

    /**
     * 创建用户名查询。
     * @param username 完整用户名
     */
    @JsonCreator
    public SampleUserQuery(@JsonProperty("username") String username) {
        this.username = username;
    }

    /**
     * 读取查询条件。
     * @return 用户名
     */
    @JsonProperty("username")
    public String username() {
        return username;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (Objects.isNull(obj) || getClass() != obj.getClass()) {
            return false;
        }
        SampleUserQuery other = (SampleUserQuery) obj;
        return Objects.equals(this.username, other.username);
    }

    @Override
    public int hashCode() {
        int result = 0;
        result = 31 * result + Objects.hashCode(username);
        return result;
    }

    @Override
    public String toString() {
        return "SampleUserQuery[username=" + username + "]";
    }
}
