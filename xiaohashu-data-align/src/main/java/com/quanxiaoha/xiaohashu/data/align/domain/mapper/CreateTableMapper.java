package com.quanxiaoha.xiaohashu.data.align.domain.mapper;

import org.apache.ibatis.annotations.Param;

/**
 * 创建七类日增量计数表。
 */
public interface CreateTableMapper {

    void createDataAlignFollowingCountTempTable(@Param("tableNameSuffix") String tableNameSuffix);

    void createDataAlignFansCountTempTable(@Param("tableNameSuffix") String tableNameSuffix);

    void createDataAlignNoteCollectCountTempTable(@Param("tableNameSuffix") String tableNameSuffix);

    void createDataAlignUserCollectCountTempTable(@Param("tableNameSuffix") String tableNameSuffix);

    void createDataAlignUserLikeCountTempTable(@Param("tableNameSuffix") String tableNameSuffix);

    void createDataAlignNoteLikeCountTempTable(@Param("tableNameSuffix") String tableNameSuffix);

    void createDataAlignNotePublishCountTempTable(@Param("tableNameSuffix") String tableNameSuffix);
}
