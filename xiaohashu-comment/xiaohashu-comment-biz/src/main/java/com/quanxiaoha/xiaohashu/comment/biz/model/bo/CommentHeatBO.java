package com.quanxiaoha.xiaohashu.comment.biz.model.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 评论热度更新数据。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommentHeatBO {
    /** 评论 ID。 */
    private Long id;
    /** 热度值。 */
    private Double heat;
    /** 所属笔记 ID，用于按笔记更新对应的热门评论 ZSet。 */
    private Long noteId;
}
