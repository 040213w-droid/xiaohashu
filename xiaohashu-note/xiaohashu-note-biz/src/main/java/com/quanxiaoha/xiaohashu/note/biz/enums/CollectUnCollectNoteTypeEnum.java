package com.quanxiaoha.xiaohashu.note.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 收藏、取消收藏操作类型。
 */
@Getter
@AllArgsConstructor
public enum CollectUnCollectNoteTypeEnum {
    COLLECT(1),
    UN_COLLECT(0);

    private final Integer code;
}
