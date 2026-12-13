package com.quanxiaoha.xiaohashu.user.biz.domain.mapper;

import org.apache.ibatis.annotations.Param;
import com.quanxiaoha.xiaohashu.user.biz.domain.dataobject.RolePermissionDO;

import java.util.List;

public interface RolePermissionDOMapper {
    int deleteByPrimaryKey(Long id);

    int insert(RolePermissionDO record);

    int insertSelective(RolePermissionDO record);

    RolePermissionDO selectByPrimaryKey(Long id);

    int updateByPrimaryKeySelective(RolePermissionDO record);

    int updateByPrimaryKey(RolePermissionDO record);

    /**
     * 鏍规嵁瑙掕壊 ID 闆嗗悎鎵归噺鏌ヨ
     *
     * @param roleIds
     * @return
     */
    List<RolePermissionDO> selectByRoleIds(@Param("roleIds") List<Long> roleIds);

}

