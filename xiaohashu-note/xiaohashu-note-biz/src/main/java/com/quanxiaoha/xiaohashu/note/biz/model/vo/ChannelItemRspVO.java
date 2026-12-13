package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 发现页频道导航项。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChannelItemRspVO {
    private Long id;
    private String name;
}
