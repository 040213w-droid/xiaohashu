package com.quanxiaoha.xiaohashu.count.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 收藏、取消收藏计数消息。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CountCollectUnCollectNoteMqDTO {
    private Long userId;
    private Long noteId;
    private Long creatorId;
    /** 0：取消收藏；1：收藏。 */
    private Integer type;
    private LocalDateTime createTime;
}
