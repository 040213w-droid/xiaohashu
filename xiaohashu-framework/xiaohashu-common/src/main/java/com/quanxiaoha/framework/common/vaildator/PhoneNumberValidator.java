package com.quanxiaoha.framework.common.vaildator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PhoneNumberValidator implements ConstraintValidator<PhoneNumber, String> {
    @Override
    public  void  initialize(PhoneNumber constraintAnnotation) {
        // 初始化
    }

    @Override
    public boolean isValid(String phoneNumber, ConstraintValidatorContext context) {
        // 验证逻辑 正则表达式  判断手机号是否为11wei
        return phoneNumber != null && phoneNumber.matches("\\d{11}");

    }
}
