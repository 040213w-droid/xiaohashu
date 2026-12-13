package com.quanxiaoha.xiaohashu.comment.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 评论删除消息，消费者负责级联删除子评论及正文。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeleteCommentMqDTO {
    private Long commentId;
}
