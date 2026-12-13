package com.quanxiaoha.xiaohashu.data.align.domain.mapper;

import org.apache.ibatis.annotations.Param;

/** 删除过期的日增量临时表。 */
public interface DeleteTableMapper {
    void deleteDataAlignFollowingCountTempTable(@Param("tableNameSuffix") String suffix);
    void deleteDataAlignFansCountTempTable(@Param("tableNameSuffix") String suffix);
    void deleteDataAlignNoteCollectCountTempTable(@Param("tableNameSuffix") String suffix);
    void deleteDataAlignUserCollectCountTempTable(@Param("tableNameSuffix") String suffix);
    void deleteDataAlignUserLikeCountTempTable(@Param("tableNameSuffix") String suffix);
    void deleteDataAlignNoteLikeCountTempTable(@Param("tableNameSuffix") String suffix);
    void deleteDataAlignNotePublishCountTempTable(@Param("tableNameSuffix") String suffix);
}
