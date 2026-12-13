package com.quanxiaoha.xiaohashu.comment.biz.model.dto;

import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;

/** 评论点赞消息；type=1 点赞，type=0 取消点赞。 */
@Data
@Builder
public class LikeUnlikeCommentMqDTO {
    private Long commentId;
    private Long userId;
    private Long id;
    private Integer type;
    private LocalDateTime createTime;
}
