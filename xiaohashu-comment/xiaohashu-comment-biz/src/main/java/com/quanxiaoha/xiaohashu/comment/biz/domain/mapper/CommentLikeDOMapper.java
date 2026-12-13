package com.quanxiaoha.xiaohashu.comment.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentLikeDO;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface CommentLikeDOMapper {
    int deleteByPrimaryKey(Long id);

    int insert(CommentLikeDO row);

    int insertSelective(CommentLikeDO row);

    CommentLikeDO selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(CommentLikeDO row);

    int updateByPrimaryKey(CommentLikeDO row);

    CommentLikeDO selectByUserIdAndCommentId(@Param("userId") Long userId, @Param("commentId") Long commentId);
    int deleteByUserIdAndCommentId(@Param("userId") Long userId, @Param("commentId") Long commentId);
    int batchInsert(@Param("rows") List<CommentLikeDO> rows);
    int deleteByCommentIds(@Param("commentIds") List<Long> commentIds);
    List<CommentLikeDO> selectByPairs(@Param("rows") List<CommentLikeDO> rows);
    /** 查询用户已点赞的全部评论 ID，用于异步初始化 Bloom。 */
    List<Long> selectCommentIdsByUserId(@Param("userId") Long userId);
}
