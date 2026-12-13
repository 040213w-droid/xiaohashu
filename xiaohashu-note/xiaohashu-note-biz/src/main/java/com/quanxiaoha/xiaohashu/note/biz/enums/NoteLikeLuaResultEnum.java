package com.quanxiaoha.xiaohashu.note.biz.enums;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Objects;

/**
 * @description: 笔记点赞：执行 Lua 脚本返回结果
 **/
@Getter
@AllArgsConstructor
public enum NoteLikeLuaResultEnum {
    // 布隆过滤器不存在
    BLOOM_NOT_EXIST(-1L),

    // 用户点赞 ZSET 不存在
    ZSET_NOT_EXIST(-2L),
    // 笔记未点赞，Lua 脚本已将笔记 ID 添加到 Bloom 过滤器
    NOTE_NOT_LIKED(0L),
    // 笔记已点赞
    NOTE_LIKED(1L),
    ;

    private final Long code;

    /**
     * 根据类型 code 获取对应的枚举
     *
     * @param code
     * @return
     */
    public static NoteLikeLuaResultEnum valueOf(Long code) {
        for (NoteLikeLuaResultEnum noteLikeLuaResultEnum : NoteLikeLuaResultEnum.values()) {
            if (Objects.equals(code, noteLikeLuaResultEnum.getCode())) {
                return noteLikeLuaResultEnum;
            }
        }
        return null;
    }
}
