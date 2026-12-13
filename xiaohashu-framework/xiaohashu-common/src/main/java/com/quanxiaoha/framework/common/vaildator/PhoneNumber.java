package com.quanxiaoha.framework.common.vaildator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


@Target({ ElementType.METHOD, ElementType.FIELD, ElementType.ANNOTATION_TYPE, ElementType.PARAMETER }) // 注解作用目标
@Retention(RetentionPolicy.RUNTIME) //注解用于指定自定义注解的保留策略   表示该注解在运行时仍然可用
@Constraint(validatedBy = PhoneNumberValidator.class)  // 注解用于指定关联的验证器类
public @interface PhoneNumber {
    String message() default "手机号格式不正确, 需为 11 位数字";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

}
