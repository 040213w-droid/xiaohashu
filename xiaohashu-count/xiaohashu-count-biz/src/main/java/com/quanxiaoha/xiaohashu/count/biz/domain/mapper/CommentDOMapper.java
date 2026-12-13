package com.quanxiaoha.xiaohashu.count.biz.domain.mapper;

import org.apache.ibatis.annotations.Param;

/** 评论计数 Mapper。 */
public interface CommentDOMapper {

    /** 更新一级评论的子评论总数。 */
    int updateChildCommentTotal(@Param("parentId") Long parentId, @Param("count") int count);

    /** 更新评论点赞总数。 */
    int updateLikeTotalByCommentId(@Param("count") Integer count, @Param("commentId") Long commentId);
}
