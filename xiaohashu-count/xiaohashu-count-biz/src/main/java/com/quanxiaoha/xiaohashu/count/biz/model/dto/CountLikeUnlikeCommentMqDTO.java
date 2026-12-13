package com.quanxiaoha.xiaohashu.count.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 评论点赞、取消点赞计数消息。 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CountLikeUnlikeCommentMqDTO {
    /** 评论 ID。 */
    private Long commentId;
    /** 操作类型：1 点赞，0 取消点赞。 */
    private Integer type;
}
