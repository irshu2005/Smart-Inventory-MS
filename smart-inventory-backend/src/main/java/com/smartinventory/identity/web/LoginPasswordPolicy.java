package com.smartinventory.identity.web;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = LoginPasswordPolicyValidator.class)
public @interface LoginPasswordPolicy {

    String message() default "The request is invalid";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
