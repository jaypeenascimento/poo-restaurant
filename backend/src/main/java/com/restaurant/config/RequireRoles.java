package com.restaurant.config;

import com.restaurant.domain.enums.UserRole;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opt-in authorization annotation for controllers and handler methods.
 * <ul>
 *   <li>No {@code @RequireRoles}: route is public (optional token is still parsed when valid).</li>
 *   <li>{@code @RequireRoles({})} or {@code @RequireRoles}: requires any authenticated user.</li>
 *   <li>{@code @RequireRoles({UserRole.MANAGER, ...})}: requires an authenticated user with one of the listed roles.</li>
 * </ul>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRoles {

    UserRole[] value() default {};
}
