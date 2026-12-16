package joshuan.cache;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Requests generation of a class holding the cache topology discovered from
 * Linux sysfs during compilation.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.SOURCE)
public @interface GenerateCacheProfile {
    String packageName();

    String className();
}
