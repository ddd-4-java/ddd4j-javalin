/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.dao.entities;

/** 描述响应中写入的Cookie及其作用范围。 */
public class CookieModel {

    private String cookieName;

    private String cookieDomain;

    private String cookiePath = "/";

    private Integer cookieMaxAge = null;

    private boolean cookieSecure = false;

    private boolean cookieHttpOnly = false;

    private String cookieValue;

    /**
     * Use the given name for cookies created by this generator.
     *
     * @see jakarta.servlet.http.Cookie#getName()
     * @param cookieName Cookie名称
     */
    public void setCookieName(String cookieName) {
        this.cookieName = cookieName;
    }

    /**
     * Return the given name for cookies created by this generator.
     * @return Cookie名称
     */
    public String getCookieName() {
        return this.cookieName;
    }

    /**
     * Use the given domain for cookies created by this generator.
     * The cookie is only visible to servers in this domain.
     *
     * @see jakarta.servlet.http.Cookie#setDomain
     * @param cookieDomain 适用域名
     */
    public void setCookieDomain(String cookieDomain) {
        this.cookieDomain = cookieDomain;
    }

    /**
     * Return the domain for cookies created by this generator, if any.
     * @return 适用域名
     */
    public String getCookieDomain() {
        return this.cookieDomain;
    }

    /**
     * Use the given path for cookies created by this generator.
     * The cookie is only visible to URLs in this path and below.
     *
     * @see jakarta.servlet.http.Cookie#setPath
     * @param cookiePath 适用路径
     */
    public void setCookiePath(String cookiePath) {
        this.cookiePath = cookiePath;
    }

    /**
     * Return the path for cookies created by this generator.
     * @return 适用路径
     */
    public String getCookiePath() {
        return this.cookiePath;
    }

    /**
     * Use the given maximum age (in seconds) for cookies created by this generator.
     * Useful special value: -1 ... not persistent, deleted when client shuts down
     *
     * @see jakarta.servlet.http.Cookie#setMaxAge
     * @param cookieMaxAge 有效期（秒）
     */
    public void setCookieMaxAge(Integer cookieMaxAge) {
        this.cookieMaxAge = cookieMaxAge;
    }

    /**
     * Return the maximum age for cookies created by this generator.
     * @return 有效期（秒）
     */
    public Integer getCookieMaxAge() {
        return this.cookieMaxAge;
    }

    /**
     * Set whether the cookie should only be sent using a secure protocol,
     * such as HTTPS (SSL). This is an indication to the receiving browser,
     * not processed by the HTTP server itself. Default is "false".
     *
     * @see jakarta.servlet.http.Cookie#setSecure
     * @param cookieSecure 是否限制为安全连接
     */
    public void setCookieSecure(boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    /**
     * Return whether the cookie should only be sent using a secure protocol,
     * such as HTTPS (SSL).
     * @return 是否限制为安全连接
     */
    public boolean isCookieSecure() {
        return this.cookieSecure;
    }

    /**
     * Set whether the cookie is supposed to be marked with the "HttpOnly" attribute.
     * <p>Note that this feature is only available on Servlet 3.0 and higher.
     *
     * @see jakarta.servlet.http.Cookie#setHttpOnly
     * @param cookieHttpOnly 是否限制脚本访问
     */
    public void setCookieHttpOnly(boolean cookieHttpOnly) {
        this.cookieHttpOnly = cookieHttpOnly;
    }

    /**
     * Return whether the cookie is supposed to be marked with the "HttpOnly" attribute.
     * @return 是否限制脚本访问
     */
    public boolean isCookieHttpOnly() {
        return this.cookieHttpOnly;
    }

    /**
     * 返回指定名称的Cookie值。
     * @return 指定名称的Cookie值
     */
    public String getCookieValue() {
        return cookieValue;
    }

    /**
     * 设置Cookie值。
     * @param cookieValue Cookie值
     */
    public void setCookieValue(String cookieValue) {
        this.cookieValue = cookieValue;
    }


}
