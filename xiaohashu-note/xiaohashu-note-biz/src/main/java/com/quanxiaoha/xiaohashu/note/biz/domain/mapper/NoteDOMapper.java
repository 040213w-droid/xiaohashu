package com.quanxiaoha.xiaohashu.note.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteDO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface NoteDOMapper {
    int deleteByPrimaryKey(Long id);

    int insert(NoteDO row);

    int insertSelective(NoteDO row);

    NoteDO selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(NoteDO row);

    /**
     * 修改笔记
     * @param row
     * @return
     */
    int updateByPrimaryKey(NoteDO row);

    /**
     * 修改笔记可见性
     * @param noteDO
     * @return
     */
    int updateVisibleOnlyMe(NoteDO noteDO);

    /**
     * 置顶笔记
     */
    int updateIsTop (NoteDO noteDO);

    /**
     * 根据笔记 ID 查询笔记是否存在
     */
    int selectCountByNoteId(Long noteId);

    /** 使用唯一递减 ID 游标查询公开且正常的已发布笔记。 */
    List<NoteDO> selectPublishedNoteListByUserIdAndCursor(
            @Param("creatorId") Long creatorId, @Param("cursor") Long cursor);

    /** 发现页查询：channelId 为空或 0 时查询全部公开笔记。 */
    List<NoteDO> selectDiscoverNoteList(@Param("channelId") Long channelId,
                                        @Param("offset") int offset,
                                        @Param("limit") int limit);

    /**
     * 个人主页列表：1=发布，2=收藏，3=点赞。
     * 三种类型统一返回公开且正常的笔记，避免在他人主页泄露私密内容。
     */
    List<NoteDO> selectProfileNoteList(@Param("userId") Long userId,
                                       @Param("type") Integer type,
                                       @Param("offset") int offset,
                                       @Param("limit") int limit);
}
