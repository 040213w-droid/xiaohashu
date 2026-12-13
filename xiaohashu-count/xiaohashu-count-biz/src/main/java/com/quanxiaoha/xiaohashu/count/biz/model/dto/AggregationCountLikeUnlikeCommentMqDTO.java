package com.quanxiaoha.xiaohashu.count.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 聚合后的评论点赞、取消点赞计数。 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AggregationCountLikeUnlikeCommentMqDTO {
    /** 评论 ID。 */
    private Long commentId;
    /** 聚合后的净计数。 */
    private Integer count;
}
