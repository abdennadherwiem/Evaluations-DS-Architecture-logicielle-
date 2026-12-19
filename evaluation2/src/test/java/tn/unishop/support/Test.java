package tn.unishop.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marque une méthode de test (équivalent minimal de @org.junit.jupiter.api.Test). */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Test {
    /** Description lisible affichée dans le rapport. */
    String value() default "";
}
