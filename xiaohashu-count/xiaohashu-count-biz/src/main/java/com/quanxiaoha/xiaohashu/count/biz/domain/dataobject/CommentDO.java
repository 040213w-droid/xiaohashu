package com.quanxiaoha.xiaohashu.count.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 评论计数实体。
 * 计数服务只映射自己需要的评论字段，避免把评论服务业务模型作为模块依赖引入。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentDO {
    private Long id;
    private Long noteId;
    private Byte level;
    private Long parentId;
    private Long likeTotal;
    private Long childCommentTotal;
}
