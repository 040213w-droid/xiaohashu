package com.quanxiaoha.xiaohashu.comment.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 评论发布后发送给计数服务的消息。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CountPublishCommentMqDTO {
    private Long noteId;
    private Long commentId;
    private Integer level;
    private Long parentId;
    /** 计数变化量：发布为 1，删除为负数。 */
    private Integer delta;
}
