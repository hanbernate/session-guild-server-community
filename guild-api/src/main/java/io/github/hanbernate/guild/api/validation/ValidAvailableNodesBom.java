package io.github.hanbernate.guild.api.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The availableNodes BOM must contain a nested {@code nodes} object. */
@Documented
@Constraint(validatedBy = ValidAvailableNodesBomValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidAvailableNodesBom {

    String message() default "bom must contain a nodes object";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
