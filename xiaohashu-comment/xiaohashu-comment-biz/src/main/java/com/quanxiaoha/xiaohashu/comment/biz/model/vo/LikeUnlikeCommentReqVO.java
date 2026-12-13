package com.quanxiaoha.xiaohashu.comment.biz.model.vo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 评论点赞/取消点赞请求。 */
@Data
public class LikeUnlikeCommentReqVO {
    @NotNull(message = "评论 ID 不能为空")
    private Long commentId;
}
