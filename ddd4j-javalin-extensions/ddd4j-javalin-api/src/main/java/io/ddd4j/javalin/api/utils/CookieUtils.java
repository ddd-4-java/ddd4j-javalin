package io.ddd4j.javalin.api.utils;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Arrays;
import java.util.Optional;

/** 按名称查找请求携带的Cookie。 */
public final class CookieUtils {

    /**
     * 返回指定名称的Cookie值。
     * @param request 当前请求
     * @param name 名称
     * @return 指定名称的Cookie值
     */
    public static String getCookieValue(HttpServletRequest request, String name) {
        return Optional.ofNullable(getCookie(request, name)).map(Cookie::getValue).orElse(null);
    }

    /**
     * 返回指定名称的Cookie。
     * @param request 当前请求
     * @param name 名称
     * @return 指定名称的Cookie
     */
    public static Cookie getCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        return Arrays.stream(cookies).filter(cookie -> cookie.getName().equals(name)).findFirst().orElse(null);
    }
}
