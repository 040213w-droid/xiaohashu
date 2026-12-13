package com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;


@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CommentDO {
    private Long id;

    private Long noteId;

    private Long userId;

    private String contentUuid;

    private Boolean isContentEmpty;

    private String imageUrl;

    private Byte level;

    private Long replyTotal;

    private Long likeTotal;

    private Long parentId;

    private Long replyCommentId;

    private Long replyUserId;

    /** 一级评论冗余的最早回复 ID，避免列表查询时扫描全部回复。 */
    private Long firstReplyCommentId;

    /** 一级评论的子评论总数。 */
    private Long childCommentTotal;

    /** 评论热度，用于一级评论排序。 */
    private java.math.BigDecimal heat;

    private Byte isTop;

    private Date createTime;

    private Date updateTime;

}
