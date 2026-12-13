package com.quanxiaoha.xiaohashu.note.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteCollectionDO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 笔记收藏记录 Mapper。
 */
public interface NoteCollectionDOMapper {

    /** 查询用户是否有效收藏了指定笔记。 */
    int selectCountByUserIdAndNoteId(@Param("userId") Long userId,
                                     @Param("noteId") Long noteId);

    /** 查询用户所有有效收藏的笔记 ID，用于初始化 Bloom 过滤器。 */
    List<Long> selectNoteIdsByUserId(Long userId);

    /** 查询用户最近的有效收藏，用于初始化最多 300 条的 ZSET。 */
    List<NoteCollectionDO> selectRecentByUserId(@Param("userId") Long userId,
                                                @Param("limit") int limit);

    /** 根据用户 ID 与笔记 ID 联合唯一键幂等更新收藏状态。 */
    int insertOrUpdate(NoteCollectionDO noteCollectionDO);
}
