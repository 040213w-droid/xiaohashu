package com.quanxiaoha.xiaohashu.data.align.model.dto;

import lombok.Data;

/** 用户关注或取消关注操作的 MQ 消息。 */
@Data
public class FollowUnfollowMqDTO {
    /** 发起操作的用户 ID。 */
    private Long userId;
    /** 被关注或被取关的目标用户 ID。 */
    private Long targetUserId;
    /** 0 表示取关，1 表示关注。 */
    private Integer type;
}
