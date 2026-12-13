package com.quanxiaoha.xiaohashu.note.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 点赞、取消点赞笔记 MQ 消息体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LikeUnlikeNoteMqDTO {
    private Long userId;
    private Long noteId;
    /** 笔记作者 ID，关系落库后用于统计作者获得的点赞数。 */
    private Long creatorId;
    private Integer type;
    private LocalDateTime createTime;
}
