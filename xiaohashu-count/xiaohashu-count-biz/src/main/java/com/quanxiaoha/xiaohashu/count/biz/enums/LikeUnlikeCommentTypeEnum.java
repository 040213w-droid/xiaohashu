package com.quanxiaoha.xiaohashu.count.biz.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 评论点赞操作类型。 */
@Getter
@AllArgsConstructor
public enum LikeUnlikeCommentTypeEnum {
    UNLIKE(0),
    LIKE(1);

    private final Integer code;

    public static LikeUnlikeCommentTypeEnum valueOf(Integer code) {
        for (LikeUnlikeCommentTypeEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
