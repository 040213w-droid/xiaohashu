package com.quanxiaoha.xiaohashu.search.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

@Getter
@AllArgsConstructor
public enum NotePublishTimeRangeEnum {
    DAY(0),
    WEEK(1),
    HALF_YEAR(2);

    private final Integer code;

    public static NotePublishTimeRangeEnum valueOf(Integer code) {
        for (NotePublishTimeRangeEnum value : values()) {
            if (Objects.equals(code, value.code)) {
                return value;
            }
        }
        return null;
    }
}
