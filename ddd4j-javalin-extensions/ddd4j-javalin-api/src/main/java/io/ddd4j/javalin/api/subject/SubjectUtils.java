package io.ddd4j.javalin.api.subject;

/** 从当前上下文读取调用主体及认证信息。 */
public class SubjectUtils {

    /**
     * 返回当前调用主体。
     * @return 当前调用主体
     */
    public static Subject getSubject() {
        Subject subject = ThreadContext.getSubject();
        if (subject == null) {
            ThreadContext.bind(subject);
        }
        return subject;
    }

    /**
     * 返回调用主体的身份。
     * @param <T> 元素类型
     * @param clazz 期望的身份类型
     * @return 调用主体的身份
     */
    @SuppressWarnings("unchecked")
    public static <T> T getPrincipal(Class<T> clazz) {
        Object principal = getSubject().getPrincipal();
        if (clazz.isAssignableFrom(principal.getClass())) {
            return (T) principal;
        }
        return null;
    }

    /**
     * 返回调用主体的身份。
     * @return 调用主体的身份
     */
    public static Object getPrincipal() {
        return getSubject().getPrincipal();
    }

    /**
     * 判断当前主体是否已通过认证。
     * @return 当前主体是否已通过认证
     */
    public static boolean isAuthenticated() {
        return getSubject().isAuthenticated();
    }

}
