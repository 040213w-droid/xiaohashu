package com.quanxiaoha.xiaohashu.search.biz.domain.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 查询
 */
public interface SelectMapper {

    /**
     * 查询笔记文档所需的全字段数据
     *
     * @param noteId 笔记 ID，按单篇笔记重建索引时传入
     * @param userId 用户 ID，用户资料变化后重建其全部笔记索引时传入
     * @return 构建笔记索引所需的完整字段
     */
    List<Map<String, Object>> selectEsNoteIndexData(@Param("noteId") Long noteId,
                                                    @Param("userId") Long userId);

    /**
     * 查询用户索引所需的全字段数据
     *
     * @param userId 用户 ID
     * @return 构建用户索引所需的完整字段
     */
    List<Map<String, Object>> selectEsUserIndexData(@Param("userId") Long userId);
}
