package com.quanxiaoha.xiaohashu.count.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户计数查询结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindUserCountRspDTO {

    private Long userId;

    private Long fansTotal;

    private Long followingTotal;

    private Long noteTotal;

    private Long likeTotal;

    private Long collectTotal;
}
