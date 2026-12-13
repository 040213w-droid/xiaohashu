package com.quanxiaoha.xiaohashu.comment.biz.model.vo;

import lombok.Builder;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

/** 评论列表返回项，包含一级评论及其最早的一条回复。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindCommentItemRspVO {
    /**
     * 评论 ID
     */
    private Long commentId;

    /**
     * 发布者用户 ID
     */
    private Long userId;

    /**
     * 头像
     */
    private String avatar;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 评论内容
     */
    private String content;

    /**
     * 评论图片地址
     */
    private String imageUrl;

    /**
     * 发布时间
     */
    private String createTime;

    /**
     * 被点赞数
     */
    private Long likeTotal;

    /**
     * 二级评论总数
     */
    private Long childCommentTotal;

    /**
     * 评论热度值，用于热门评论排序和 Redis ZSet 缓存。
     */
    private BigDecimal heat;

    /**
     * 最早回复的评论
     */
    private FindCommentItemRspVO firstReplyComment;

}
