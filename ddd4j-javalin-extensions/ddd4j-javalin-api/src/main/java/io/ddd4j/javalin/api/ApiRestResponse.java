/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.ToString;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * model for interacting with client.
 */
@ApiModel(value = "ApiRestResponse", description = "接口响应对象")
@ToString
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApiRestResponse<T extends Object> {

    @ApiModelProperty(name = "code", dataType = "String", value = "成功或异常编码")
    private final int code;

    @ApiModelProperty(name = "status", dataType = "String", value = "旧接口成功、失败或异常辅助判断标记:success、fail、error", allowableValues = "success,fail,error")
    private final String status;

    @ApiModelProperty(name = "message", dataType = "String", value = "成功或异常消息")
    private final String message;

    @ApiModelProperty(name = "data", dataType = "java.lang.Object", value = "成功或异常数据")
    private T data;

    @ApiModelProperty(name = "error", dataType = "java.util.List<Map<String, String>>", value = "校验失败信息")
    private List<Map<String, String>> error;

    /** 创建接口响应。 */
    public ApiRestResponse() {
        this.code = ApiCode.SC_SUCCESS.getCode();
        this.status = Constants.RT_SUCCESS;
        this.message = ApiCode.SC_SUCCESS.getReason();
    }

    /**
     * 按提供编码、状态和默认文案的业务码创建接口响应。
     * @param code 提供编码、状态和默认文案的业务码
     */
    protected ApiRestResponse(final ApiCode code) {
        this.code = code.getCode();
        ;
        this.status = code.getStatus();
        this.message = code.getReason();
    }

    /**
     * 按提供编码、状态和默认文案的业务码、业务数据创建接口响应。
     * @param code 提供编码、状态和默认文案的业务码
     * @param data 业务数据
     */
    protected ApiRestResponse(final ApiCode code, final T data) {
        this.code = code.getCode();
        ;
        this.status = code.getStatus();
        this.message = code.getReason();
        this.data = data;
    }

    /**
     * 按提供编码、状态和默认文案的业务码创建接口响应。
     * @param code 提供编码、状态和默认文案的业务码
     */
    protected ApiRestResponse(final CustomApiCode code) {
        this.code = code.getCode();
        ;
        this.status = code.getStatus();
        this.message = code.getReason();
    }

    /**
     * 按提供编码、状态和默认文案的业务码、业务数据创建接口响应。
     * @param code 提供编码、状态和默认文案的业务码
     * @param data 业务数据
     */
    protected ApiRestResponse(final CustomApiCode code, final T data) {
        this.code = code.getCode();
        ;
        this.status = code.getStatus();
        this.message = code.getReason();
        this.data = data;
    }

    /**
     * 按提供编码、状态和默认文案的业务码、响应消息、业务数据创建接口响应。
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @param data 业务数据
     */
    protected ApiRestResponse(final ApiCode code, final String message, final T data) {
        this.code = code.getCode();
        ;
        this.status = code.getStatus();
        this.message = message;
        this.data = data;
    }

    /**
     * 按提供编码、状态和默认文案的业务码、响应消息、业务数据、逐项校验错误创建接口响应。
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @param data 业务数据
     * @param error 逐项校验错误
     */
    protected ApiRestResponse(final ApiCode code, final String message, final T data, List<Map<String, String>> error) {
        this.code = code.getCode();
        ;
        this.status = code.getStatus();
        this.message = message;
        this.data = data;
        this.error = error;
    }

    /**
     * 按业务编码、响应消息创建接口响应。
     * @param code 业务编码
     * @param message 响应消息
     */
    protected ApiRestResponse(final int code, final String message) {
        this(code, Constants.RT_SUCCESS, message);
    }

    /**
     * 按业务编码、状态标记、响应消息创建接口响应。
     * @param code 业务编码
     * @param status 状态标记
     * @param message 响应消息
     */
    protected ApiRestResponse(final int code, final String status, final String message) {
        this.code = code;
        this.status = status;
        this.message = message;
    }

    /**
     * 按业务编码、响应消息、业务数据创建接口响应。
     * @param code 业务编码
     * @param message 响应消息
     * @param data 业务数据
     */
    protected ApiRestResponse(final int code, final String message, final T data) {
        this(code, Constants.RT_SUCCESS, message, data);
    }

    /**
     * 按业务编码、状态标记、响应消息、业务数据创建接口响应。
     * @param code 业务编码
     * @param status 状态标记
     * @param message 响应消息
     * @param data 业务数据
     */
    protected ApiRestResponse(final int code, final String status, final String message, final T data) {
        this.code = code;
        this.status = status;
        this.message = message;
        this.data = data;
    }

    // success -----------------------------------------------------------------

    /**
     * 创建接口响应。
     * @param <T> 响应数据类型
     * @param message 响应消息
     * @return 成功响应
     */
    public static <T> ApiRestResponse<T> success(final String message) {
        return of(ApiCode.SC_SUCCESS, message, null);
    }

    /**
     * 创建接口响应。
     * @param <T> 响应数据类型
     * @param data 业务数据
     * @return 成功响应
     */
    public static <T> ApiRestResponse<T> success(final T data) {
        return of(ApiCode.SC_SUCCESS, data);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param data 业务数据
     * @return 成功响应
     */
    public static <T> ApiRestResponse<T> success(final ApiCode code, final T data) {
        return of(code, data);
    }

    /**
     * 创建接口响应，默认使用成功状态。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param message 响应消息
     * @return 成功响应
     */
    public static <T> ApiRestResponse<T> success(final int code, final String message) {
        return of(code, Constants.RT_SUCCESS, message);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @return 成功响应
     */
    public static <T> ApiRestResponse<T> success(final ApiCode code, final String message) {
        return of(code, message, null);
    }

    // fail -----------------------------------------------------------------

    /**
     * 创建接口响应。
     * @param <T> 响应数据类型
     * @param message 响应消息
     * @return 业务失败响应
     */
    public static <T> ApiRestResponse<T> fail(final String message) {
        return of(ApiCode.SC_FAIL, message, null);
    }

    /**
     * 创建接口响应。
     * @param <T> 响应数据类型
     * @param data 业务数据
     * @return 业务失败响应
     */
    public static <T> ApiRestResponse<T> fail(final T data) {
        return of(ApiCode.SC_FAIL, data);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param data 业务数据
     * @return 业务失败响应
     */
    public static <T> ApiRestResponse<T> fail(final ApiCode code, final T data) {
        return of(code, data);
    }

    /**
     * 创建接口响应，默认使用成功状态。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param message 响应消息
     * @return 业务失败响应
     */
    public static <T> ApiRestResponse<T> fail(final int code, final String message) {
        return of(code, Constants.RT_FAIL, message);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @return 业务失败响应
     */
    public static <T> ApiRestResponse<T> fail(final ApiCode code, final String message) {
        return of(code, message, null);
    }

    // error -----------------------------------------------------------------

    /**
     * 创建接口响应。
     * @param <T> 响应数据类型
     * @param message 响应消息
     * @return 错误响应
     */
    public static <T> ApiRestResponse<T> error(final String message) {
        return of(ApiCode.SC_INTERNAL_SERVER_ERROR, message, null);
    }

    /**
     * 创建接口响应。
     * @param <T> 响应数据类型
     * @param data 业务数据
     * @return 错误响应
     */
    public static <T> ApiRestResponse<T> error(final T data) {
        return of(ApiCode.SC_INTERNAL_SERVER_ERROR, data);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param data 业务数据
     * @return 错误响应
     */
    public static <T> ApiRestResponse<T> error(final ApiCode code, final T data) {
        return of(code, data);
    }

    /**
     * 创建接口响应，默认使用成功状态。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param message 响应消息
     * @return 错误响应
     */
    public static <T> ApiRestResponse<T> error(final int code, final String message) {
        return of(code, Constants.RT_ERROR, message);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @return 错误响应
     */
    public static <T> ApiRestResponse<T> error(final ApiCode code, final String message) {
        return of(code, message, null);
    }

    /**
     * 创建接口响应，从业务码读取状态并附带逐项校验错误。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @param error 逐项校验错误
     * @return 错误响应
     */
    public static <T> ApiRestResponse<T> error(final ApiCode code, final String message, List<Map<String, String>> error) {
        return of(code, message, null, error);
    }

    // -----------------------------------------------------------------

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final ApiCode code) {
        return new ApiRestResponse<T>(code);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param data 业务数据
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final ApiCode code, final T data) {
        return new ApiRestResponse<T>(code, data);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @param data 业务数据
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final ApiCode code, final String message, final T data) {
        return new ApiRestResponse<T>(code, message, data);
    }

    /**
     * 创建接口响应，从业务码读取状态并附带逐项校验错误。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param message 响应消息
     * @param data 业务数据
     * @param error 逐项校验错误
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final ApiCode code, final String message, final T data, List<Map<String, String>> error) {
        return new ApiRestResponse<T>(code, message, data, error);
    }

    /**
     * 创建接口响应，默认使用成功状态。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param message 响应消息
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final String code, final String message) {
        return new ApiRestResponse<T>(Integer.parseInt(code), message);
    }

    /**
     * 创建接口响应，默认使用成功状态。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param message 响应消息
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final int code, final String message) {
        return new ApiRestResponse<T>(code, message);
    }

    /**
     * 创建接口响应，使用传入的状态标记。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param status 状态标记
     * @param message 响应消息
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final String code, final String status, final String message) {
        return of(Integer.parseInt(code), status, message, null);
    }

    /**
     * 创建接口响应，使用传入的状态标记。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param status 状态标记
     * @param message 响应消息
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final int code, final String status, final String message) {
        return of(code, status, message, null);
    }

    /**
     * 创建接口响应，使用传入的状态标记。
     * @param <T> 响应数据类型
     * @param code 业务编码
     * @param status 状态标记
     * @param message 响应消息
     * @param data 业务数据
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final int code, final String status, final String message, final T data) {
        return new ApiRestResponse<T>(code, status, message, data);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final CustomApiCode code) {
        return new ApiRestResponse<T>(code);
    }

    /**
     * 创建接口响应，从业务码读取状态。
     * @param <T> 响应数据类型
     * @param code 提供编码、状态和默认文案的业务码
     * @param data 业务数据
     * @return 按指定字段构造的响应
     */
    public static <T> ApiRestResponse<T> of(final CustomApiCode code, final T data) {
        return new ApiRestResponse<T>(code, data);
    }


    /**
     * 返回业务编码。
     * @return 业务编码
     */
    public int getCode() {
        return code;
    }

    /**
     * 返回状态标记。
     * @return 状态标记
     */
    public String getStatus() {
        return status;
    }

    /**
     * 返回响应消息。
     * @return 响应消息
     */
    public String getMessage() {
        return message;
    }

    /**
     * 返回业务数据。
     * @return 业务数据
     */
    public T getData() {
        return data;
    }

    /**
     * 返回逐项校验错误。
     * @return 逐项校验错误
     */
    @JsonIgnore
    public List<Map<String, String>> getError() {
        return error;
    }

    /**
     * 判断状态或编码是否表示成功。
     * @return 状态或编码是否表示成功
     */
    @JsonIgnore
    public boolean isSuccess() {
        return status == Constants.RT_SUCCESS || code == ApiCodeValue.SC_SUCCESS;
    }

    /**
     * 返回包含编码、状态、消息和数据的映射。
     * @return 包含编码、状态、消息和数据的映射
     */
    public Map<String, Object> toMap() {
        Map<String, Object> rtMap = new HashMap<String, Object>();
        rtMap.put("code", code);
        rtMap.put("status", status);
        rtMap.put("message", message);
        rtMap.put("data", data);
        return rtMap;
    }

}
