package com.quanxiaoha.xiaohashu.note.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.TopicDO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TopicDOMapper {
    int deleteByPrimaryKey(Long id);

    int insert(TopicDO row);

    int insertSelective(TopicDO row);

    TopicDO selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(TopicDO row);

    int updateByPrimaryKey(TopicDO row);

    String selectNameByPrimaryKey(Long id);

    /** 按名称模糊查询话题；keyword 为空时返回最近使用的话题。 */
    List<TopicDO> selectActiveByKeyword(@Param("keyword") String keyword);
}
