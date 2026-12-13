package com.quanxiaoha.xiaohashu.user.relation.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;


@AllArgsConstructor
@NoArgsConstructor
@Data
@Builder
public class FollowingDO {
    private Long id;

    private Long userId;

    private Long followingUserId;

    private Date createTime;

}