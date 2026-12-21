package io.ddd4j.javalin.api.subject;

import java.util.Collection;
import java.util.List;

/** 提供调用主体的身份和权限判断。 */
public interface Subject {

    /**
     * 返回调用主体的身份。
     * @return 调用主体的身份
     */
    Object getPrincipal();

    /**
     * 返回指定权限的检查结果。
     * @param permission 需要检查的权限
     * @return 指定权限的检查结果
     */
    boolean isPermitted(String permission);

    /**
     * 返回按传入顺序排列的逐项权限检查结果。
     * @param permissions 需要检查的权限列表
     * @return 按传入顺序排列的逐项权限检查结果
     */
    boolean[] isPermitted(String... permissions);

    /**
     * 判断是否具备全部指定权限。
     * @param permissions 需要检查的权限列表
     * @return 是否具备全部指定权限
     */
    boolean isPermittedAll(String... permissions);

    /**
     * Returns {@code true} if this Subject has the specified role, {@code false} otherwise.
     *
     * @param roleIdentifier the application-specific role identifier (usually a role id or role name).
     * @return {@code true} if this Subject has the specified role, {@code false} otherwise.
     */
    boolean hasRole(String roleIdentifier);

    /**
     * Checks if this Subject has the specified roles, returning a boolean array indicating
     * which roles are associated.
     *
     * This is primarily a performance-enhancing method to help reduce the number of
     * {@link #hasRole} invocations over the wire in client/server systems.
     *
     * @param roleIdentifiers the application-specific role identifiers to check (usually role ids or role names).
     * @return a boolean array where indices correspond to the index of the
     * roles in the given identifiers.  A true value indicates this Subject has the
     * role at that index.  False indicates this Subject does not have the role at that index.
     */
    boolean[] hasRoles(List<String> roleIdentifiers);

    /**
     * Returns {@code true} if this Subject has all of the specified roles, {@code false} otherwise.
     *
     * @param roleIdentifiers the application-specific role identifiers to check (usually role ids or role names).
     * @return true if this Subject has all the roles, false otherwise.
     */
    boolean hasAllRoles(Collection<String> roleIdentifiers);

    /**
     * Returns {@code true} if this Subject/user proved their identity <em>during their current session</em>
     * by providing valid credentials matching those known to the system, {@code false} otherwise.
     *
     * Note that even if this Subject's identity has been remembered via 'remember me' services, this method will
     * still return {@code false} unless the user has actually logged in with proper credentials <em>during their
     * current session</em>.  See the {@link #isRemembered() isRemembered()} method JavaDoc for more.
     *
     * @return {@code true} if this Subject proved their identity during their current session
     * by providing valid credentials matching those known to the system, {@code false} otherwise.
     * @since 0.9
     */
    boolean isAuthenticated();

    /**
     * 判断当前身份是否由记住登录状态恢复。
     * @return 当前身份是否由记住登录状态恢复
     */
    boolean isRemembered();

}
