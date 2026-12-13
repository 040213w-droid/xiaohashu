package com.quanxiaoha.xiaohashu.count.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.count.biz.domain.dataobject.NoteCountDO;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface NoteCountDOMapper {
    int deleteByPrimaryKey(Long id);

    int insert(NoteCountDO row);

    int insertSelective(NoteCountDO row);

    NoteCountDO selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(NoteCountDO row);

    int updateByPrimaryKey(NoteCountDO row);

    /**
     * 添加笔记计数记录或更新笔记点赞数
     * @param count
     * @param noteId
     * @return
     */
    int insertOrUpdateLikeTotalByNoteId(@Param("count") Integer count, @Param("noteId") Long noteId);

    /** 新增记录或累加笔记收藏数。 */
    int insertOrUpdateCollectTotalByNoteId(@Param("count") Integer count,
                                           @Param("noteId") Long noteId);

    /** 累加笔记评论总数。 */
    int insertOrUpdateCommentTotalByNoteId(@Param("count") int count,
                                           @Param("noteId") Long noteId);

    /** 一次查询最多 20 篇笔记，避免列表页产生 N+1 SQL。 */
    List<NoteCountDO> selectByNoteIds(@Param("noteIds") List<Long> noteIds);
}
