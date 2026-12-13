package com.quanxiaoha.xiaohashu.note.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteLikeDO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 笔记点赞记录查询 Mapper。
 */
public interface NoteLikeDOMapper {

    /**
     * 查询用户是否已点赞指定笔记。
     *
     * @param userId 用户 ID
     * @param noteId 笔记 ID
     * @return 有效点赞记录数量
     */
    int selectCountByUserIdAndNoteId(@Param("userId") Long userId,
                                     @Param("noteId") Long noteId);

    List<Long> selectNoteIdsByUserId(Long userId);

    /**
     * 查询用户的有效点赞记录，用于初始化 Redis ZSET。
     */
    List<NoteLikeDO> selectByUserId(Long userId);

    /**
     * 根据用户和笔记的唯一键幂等新增或更新点赞状态。
     */
    int insertOrUpdate(NoteLikeDO noteLikeDO);

    /**
     * 取消点赞
     * @param noteLikeDO
     * @return
     */
    int update2UnlikeByUserIdAndNoteId(NoteLikeDO noteLikeDO);

    int batchInsertOrUpdate(@Param("noteLikeDOS") List<NoteLikeDO> noteLikeDOS);
}
