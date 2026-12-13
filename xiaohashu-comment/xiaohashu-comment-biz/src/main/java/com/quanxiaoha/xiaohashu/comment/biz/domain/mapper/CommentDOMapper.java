package com.quanxiaoha.xiaohashu.comment.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentDO;
import com.quanxiaoha.xiaohashu.comment.biz.model.bo.CommentBO;
import com.quanxiaoha.xiaohashu.comment.biz.model.bo.CommentHeatBO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface CommentDOMapper {
    int deleteByPrimaryKey(Long id);

    int insert(CommentDO row);

    int insertSelective(CommentDO row);

    CommentDO selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(CommentDO row);

    int updateByPrimaryKey(CommentDO row);

    List<CommentDO> selectByCommentIds(@Param("commentIds") List<Long> commentIds);

    int batchInsert(@Param("comments") List<CommentBO> comments);

    Long selectCommentTotalByNoteId(@Param("noteId") Long noteId);

    List<CommentDO> selectPageList(@Param("noteId") Long noteId,
                                   @Param("offset") long offset,
                                   @Param("pageSize") long pageSize);

    List<CommentDO> selectTwoLevelCommentByIds(@Param("commentIds") List<Long> commentIds);

    int incrementLikeTotal(@Param("commentId") Long commentId, @Param("delta") int delta);

    int deleteByIds(@Param("commentIds") List<Long> commentIds);
    List<Long> selectChildIds(@Param("parentId") Long parentId);
    Long selectChildTotal(@Param("parentId") Long parentId);
    List<CommentDO> selectChildPageList(@Param("parentId") Long parentId, @Param("offset") long offset, @Param("pageSize") long pageSize);
    /** 批量更新评论热度值。 */
    int batchUpdateHeatByCommentIds(@Param("commentIds") List<Long> commentIds,
                                    @Param("commentHeatBOS") List<CommentHeatBO> commentHeatBOS);

    int incrementChildCommentTotal(@Param("parentId") Long parentId, @Param("delta") int delta);
    int setFirstReplyCommentIdIfAbsent(@Param("parentId") Long parentId, @Param("commentId") Long commentId);
    int updateFirstReplyCommentId(@Param("parentId") Long parentId, @Param("commentId") Long commentId);
    /** 更新一级评论的 first_reply_comment_id。 */
    int updateFirstReplyCommentIdByPrimaryKey(@Param("firstReplyCommentId") Long firstReplyCommentId,
                                              @Param("id") Long id);
    CommentDO selectEarliestByParentId(@Param("parentId") Long parentId);
    List<Long> selectIdsByReplyCommentIds(@Param("replyCommentIds") List<Long> replyCommentIds);
}
