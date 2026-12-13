package com.quanxiaoha.xiaohashu.user.biz.domain.mapper;

import com.quanxiaoha.xiaohashu.user.biz.domain.dataobject.UserDO;
import jdk.jfr.MemoryAddress;
import org.apache.ibatis.annotations.Param;

import java.util.List;


public interface UserDOMapper {
    int deleteByPrimaryKey(Long id);

    int insert(UserDO row);

    int insertSelective(UserDO row);

    UserDO selectByPrimaryKey(Long id);
    UserDO selectByPhone(String phone);

    int updateByPrimaryKeySelective(UserDO row);

    /**
     * 批量查询用户信息
     *
     * @param ids
     * @return
     */
    List<UserDO> selectByIds(@Param("ids") List<Long> ids);

    int updateByPrimaryKey(UserDO row);
}
