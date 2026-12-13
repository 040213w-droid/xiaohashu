package com.quanxiaoha.framework.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @description: 逻辑删除
 **/
@Getter
@AllArgsConstructor
public enum DeletedEnum {

    YES(true),
    NO(false);

    private final Boolean value;  //用来给每个枚举值关联实际的布尔值
    //这样业务代码使用含义清楚的 YES、NO，而数据库或 MyBatis 映射时使用 true、false。
    // 如果代码里只需要判断枚举本身、不需要对应的布尔值，这个字段才可以省略。
}
