package com.smartinventory.identity.web;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class LoginPasswordPolicyValidator implements ConstraintValidator<LoginPasswordPolicy, LoginRequest> {

    @Override
    public boolean isValid(LoginRequest value, ConstraintValidatorContext context) {
        if (value == null || value.username() == null || value.password() == null) {
            return true;
        }
        return !value.password().equalsIgnoreCase(value.username());
    }
}
