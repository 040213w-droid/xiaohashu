package com.quanxiaoha.xiaohashu.data.align.domain.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 对齐成功后批量删除日增量表中的待处理 ID。 */
public interface DeleteMapper {
    void batchDeleteDataAlignFollowingCountTempTable(@Param("tableNameSuffix") String suffix, @Param("ids") List<Long> ids);
    void batchDeleteDataAlignFansCountTempTable(@Param("tableNameSuffix") String suffix, @Param("ids") List<Long> ids);
    void batchDeleteDataAlignNoteCollectCountTempTable(@Param("tableNameSuffix") String suffix, @Param("ids") List<Long> ids);
    void batchDeleteDataAlignUserCollectCountTempTable(@Param("tableNameSuffix") String suffix, @Param("ids") List<Long> ids);
    void batchDeleteDataAlignUserLikeCountTempTable(@Param("tableNameSuffix") String suffix, @Param("ids") List<Long> ids);
    void batchDeleteDataAlignNotePublishCountTempTable(@Param("tableNameSuffix") String suffix, @Param("ids") List<Long> ids);
    void batchDeleteDataAlignNoteLikeCountTempTable(@Param("tableNameSuffix") String suffix, @Param("ids") List<Long> ids);
}
