package cpw.mods.fml.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** What SugarTabFml uses of FML 1.3.2 to 1.7.10, only for the compiler. No single version has all of it, and each ignores what it doesn't know. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Mod {
    String modid();

    String name() default "";

    String version() default "";

    String acceptedMinecraftVersions() default "";

    /** Since 1.7. */
    String acceptableRemoteVersions() default "";

    /** Since 1.7. */
    String guiFactory() default "";

    /** Until 1.6.4. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Init {
    }

    /** Since 1.6. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface EventHandler {
    }
}
