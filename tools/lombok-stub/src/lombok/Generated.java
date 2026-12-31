package lombok;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Minimal stand-in for lombok.Generated.
 *
 * The real lombok jar is a compileOnly dependency of this project and is not present in the
 * local Gradle cache, so a direct javac invocation cannot resolve the import. The annotation is
 * source retention and is only used without arguments, so this stub is enough to compile.
 */
@Documented
@Target({ElementType.PACKAGE, ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR,
        ElementType.FIELD, ElementType.LOCAL_VARIABLE, ElementType.PARAMETER})
@Retention(RetentionPolicy.SOURCE)
public @interface Generated {
    String[] value() default "";

    String date() default "";

    String comments() default "";
}
