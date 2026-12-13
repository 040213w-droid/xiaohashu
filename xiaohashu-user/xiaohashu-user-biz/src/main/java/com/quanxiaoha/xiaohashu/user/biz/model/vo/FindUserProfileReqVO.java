package com.quanxiaoha.xiaohashu.user.biz.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 获取用户主页信息入参；userId 为空时查询当前登录用户。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindUserProfileReqVO {
    private Long userId;
}
