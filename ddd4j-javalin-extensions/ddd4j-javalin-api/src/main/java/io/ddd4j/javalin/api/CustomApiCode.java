package io.ddd4j.javalin.api;

/** 提供业务方自定义的响应编码、状态和原因。 */
public interface CustomApiCode {

    /**
     * 返回业务编码。
     * @return 业务编码
     */
    int getCode();

    /**
     * 返回响应原因。
     * @return 响应原因
     */
    String getReason();

    /**
     * 返回状态标记。
     * @return 状态标记
     */
    default String getStatus() {
        return Constants.RT_SUCCESS;
    }

    ;

}
