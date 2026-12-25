package io.github.hanbernate.guild.api.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Workspace ids within one node snapshot must be unique. */
@Documented
@Constraint(validatedBy = UniqueWorkspaceIdsValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface UniqueWorkspaceIds {

    String message() default "workspace ids must be unique within one node snapshot";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
