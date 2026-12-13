package com.quanxiaoha.xiaohashu.data.align.domain.mapper;

import org.apache.ibatis.annotations.Param;

/** 把重新计算出的真实总数更新到计数表。 */
public interface UpdateMapper {
    int updateUserFollowingTotalByUserId(@Param("userId") long userId, @Param("total") int total);
    int updateUserFansTotalByUserId(@Param("userId") long userId, @Param("total") int total);
    int updateUserCollectTotalByUserId(@Param("userId") long userId, @Param("total") int total);
    int updateUserLikeTotalByUserId(@Param("userId") long userId, @Param("total") int total);
    int updateUserNoteTotalByUserId(@Param("userId") long userId, @Param("total") int total);
    int updateNoteCollectTotalByNoteId(@Param("noteId") long noteId, @Param("total") int total);
    int updateNoteLikeTotalByNoteId(@Param("noteId") long noteId, @Param("total") int total);
}
