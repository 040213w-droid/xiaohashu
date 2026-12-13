package com.quanxiaoha.xiaohashu.search.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 笔记可见范围。
 */
@Getter
@AllArgsConstructor
public enum NoteVisibleEnum {
    PUBLIC(0),
    PRIVATE(1);

    private final Integer code;
}
