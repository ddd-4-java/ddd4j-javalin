package io.ddd4j.javalin.api.utils;

import io.ddd4j.javalin.api.XHeaders;
import lombok.extern.slf4j.Slf4j;
import org.springframework.biz.utils.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

/** 读取当前Servlet请求、设备标识与请求属性。 */
@Slf4j
public class WebUtils {

    /**
     * 返回从请求中提取的设备标识。
     * @param request 当前请求
     * @return 从请求中提取的设备标识
     */
    public static String getDeviceId(HttpServletRequest request) {
        // 1、判断是否 Apple 设备
        String deviceId = request.getHeader(XHeaders.X_DEVICE_IDFA);
        if (!StringUtils.hasText(deviceId)) {
            deviceId = request.getHeader(XHeaders.X_DEVICE_OAID);
        }
        if (!StringUtils.hasText(deviceId)) {
            deviceId = request.getHeader(XHeaders.X_DEVICE_OPENUDID);
        }
        // 2、判断是否 Android 设备
        if (!StringUtils.hasText(deviceId)) {
            deviceId = request.getHeader(XHeaders.X_DEVICE_IMEI);
        }
        if (!StringUtils.hasText(deviceId)) {
            deviceId = request.getHeader(XHeaders.X_DEVICE_ANDROIDID);
        }
        if (!StringUtils.hasText(deviceId)) {
            deviceId = request.getHeader(XHeaders.X_DEVICE_OAID);
        }
        return deviceId;
    }

    /**
     * 返回当前线程关联的Servlet请求。
     * @return 当前线程关联的Servlet请求
     */
    public static HttpServletRequest getHttpServletRequest() {
        try {
            RequestAttributes requestAttributes = getRequestAttributesSafely();
            if (requestAttributes != null) {
                return ((ServletRequestAttributes) requestAttributes).getRequest();
            }
        } catch (Exception e) {
            log.error(e.getMessage());
        }
        return null;
    }

    /**
     * 返回当前请求的上下文属性。
     * @return 当前请求的上下文属性
     */
    public static RequestAttributes getRequestAttributesSafely() {
        RequestAttributes requestAttributes = null;
        try {
            requestAttributes = RequestContextHolder.currentRequestAttributes();
        } catch (IllegalStateException e) {

        }
        return requestAttributes;
    }

}
