package io.ddd4j.javalin.sample.mybatistc;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

/**
 * HTTP 用户快照。写入时由数据库生成主键，更新时以路由主键为准。
 */
public final class SampleUser {

    private static final long serialVersionUID = 0L;

    private final Long id;

    private final String username;

    private final String email;

    /**
     * 便捷工厂方法。
     *
     * @param id 主键
     * @param username 用户名
     * @param email 邮箱
     * @return 新建的 SampleUser
     */
    public static SampleUser of(Long id, String username, String email) {
        return new SampleUser(id, username, email);
    }

    /**
     * 从用户 JSON 恢复快照。
     *
     * @param id 用户标识
     * @param username 用户名
     * @param email 联系邮箱
     */
    @JsonCreator
    public SampleUser(@JsonProperty("id") Long id, @JsonProperty("username") String username, @JsonProperty("email") String email) {
        this.id = id;
        this.username = username;
        this.email = email;
    }

    /**
     * 返回用户主键。
     * @return 用户标识
     */
    @JsonProperty("id")
    public Long id() {
        return id;
    }

    /**
     * 返回用户名。
     * @return 用户名
     */
    @JsonProperty("username")
    public String username() {
        return username;
    }

    /**
     * 返回联系邮箱。
     * @return 邮箱
     */
    @JsonProperty("email")
    public String email() {
        return email;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (Objects.isNull(obj) || getClass() != obj.getClass()) {
            return false;
        }
        SampleUser other = (SampleUser) obj;
        return Objects.equals(this.id, other.id) && Objects.equals(this.username, other.username) && Objects.equals(this.email, other.email);
    }

    @Override
    public int hashCode() {
        int result = 0;
        result = 31 * result + Objects.hashCode(id);
        result = 31 * result + Objects.hashCode(username);
        result = 31 * result + Objects.hashCode(email);
        return result;
    }

    @Override
    public String toString() {
        return "SampleUser[id=" + id + ", username=" + username + ", email=" + email + "]";
    }
}
