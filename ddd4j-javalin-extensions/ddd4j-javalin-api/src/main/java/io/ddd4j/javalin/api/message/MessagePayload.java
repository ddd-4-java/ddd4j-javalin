package io.ddd4j.javalin.api.message;

import io.swagger.annotations.ApiModelProperty;

import jakarta.validation.constraints.NotBlank;

import java.awt.TrayIcon.MessageType;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/** 消息类型、请求头与正文的传输载体。 */
@SuppressWarnings("serial")
public class MessagePayload implements Serializable {

    /**
     * 消息类型
     */
    protected MessageType type;
    /**
     * 应用Key
     */
    private String appKey;
    /**
     * 消息ID
     */
    protected String uuid;
    /**
     * 消息头内容
     */
    protected Map<String, String> header = new HashMap<String, String>();

    /**
     * 消息体内容
     */
    @ApiModelProperty(value = "body", required = true, dataType = "String", notes = "消息内容")
    @NotBlank(message = "消息内容必填")
    private String body;

    /** 以键值对表示的消息正文。 */
    protected Map<String, String> bodyMap = new HashMap<String, String>();

    /**
     * 返回消息类型。
     * @return 消息类型
     */
    public MessageType getType() {
        return type;
    }

    /**
     * 设置消息类型。
     * @param type 消息类型
     */
    public void setType(MessageType type) {
        this.type = type;
    }

    /**
     * 返回应用标识。
     * @return 应用标识
     */
    public String getAppKey() {
        return appKey;
    }

    /**
     * 设置应用键。
     * @param appKey 应用键
     */
    public void setAppKey(String appKey) {
        this.appKey = appKey;
    }

    /**
     * 返回消息唯一标识。
     * @return 消息唯一标识
     */
    public String getUuid() {
        return uuid;
    }

    /**
     * 设置消息唯一标识。
     * @param uuid 消息唯一标识
     */
    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    /**
     * 返回消息头。
     * @return 消息头
     */
    public Map<String, String> getHeader() {
        return header;
    }

    /**
     * 设置消息头。
     * @param header 消息头
     */
    public void setHeader(Map<String, String> header) {
        this.header = header;
    }

    /**
     * 返回消息正文。
     * @return 消息正文
     */
    public String getBody() {
        return body;
    }

    /**
     * 设置消息正文。
     * @param body 消息正文
     */
    public void setBody(String body) {
        this.body = body;
    }

    /**
     * 返回以键值对表示的消息正文。
     * @return 以键值对表示的消息正文
     */
    public Map<String, String> getBodyMap() {
        return bodyMap;
    }

    /**
     * 设置以键值对表示的消息正文。
     * @param bodyMap 以键值对表示的消息正文
     */
    public void setBodyMap(Map<String, String> bodyMap) {
        this.bodyMap = bodyMap;
    }

}
