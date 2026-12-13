package com.quanxiaoha.xiaohashu.search.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Canal 判断笔记是否应保留在搜索索引中的状态枚举。
 */
@Getter
@AllArgsConstructor
public enum NoteStatusEnum {
    BE_EXAMINE(0),
    NORMAL(1),
    DELETED(2),
    DOWNED(3);

    private final Integer code;
}
