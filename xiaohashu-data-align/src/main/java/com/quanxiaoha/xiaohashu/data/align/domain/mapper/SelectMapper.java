package com.quanxiaoha.xiaohashu.data.align.domain.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 查询日增量 ID 以及业务表中的真实计数。 */
public interface SelectMapper {
    List<Long> selectBatchFromDataAlignFollowingCountTempTable(@Param("tableNameSuffix") String suffix, @Param("batchSize") int batchSize);
    List<Long> selectBatchFromDataAlignFansCountTempTable(@Param("tableNameSuffix") String suffix, @Param("batchSize") int batchSize);
    List<Long> selectBatchFromDataAlignNoteCollectCountTempTable(@Param("tableNameSuffix") String suffix, @Param("batchSize") int batchSize);
    List<Long> selectBatchFromDataAlignUserCollectCountTempTable(@Param("tableNameSuffix") String suffix, @Param("batchSize") int batchSize);
    List<Long> selectBatchFromDataAlignUserLikeCountTempTable(@Param("tableNameSuffix") String suffix, @Param("batchSize") int batchSize);
    List<Long> selectBatchFromDataAlignNotePublishCountTempTable(@Param("tableNameSuffix") String suffix, @Param("batchSize") int batchSize);
    List<Long> selectBatchFromDataAlignNoteLikeCountTempTable(@Param("tableNameSuffix") String suffix, @Param("batchSize") int batchSize);

    int selectCountFromFollowingTableByUserId(@Param("userId") long userId);
    int selectCountFromFansTableByUserId(@Param("userId") long userId);
    int selectCountFromNoteCollectTableByNoteId(@Param("noteId") long noteId);
    int selectUserReceivedCollectCountByUserId(@Param("userId") long userId);
    int selectUserReceivedLikeCountByUserId(@Param("userId") long userId);
    int selectNotePublishCountByUserId(@Param("userId") long userId);
    int selectCountFromNoteLikeTableByNoteId(@Param("noteId") long noteId);
}
