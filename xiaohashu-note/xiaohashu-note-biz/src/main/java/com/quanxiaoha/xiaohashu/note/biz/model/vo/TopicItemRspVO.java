package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 话题选择项。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopicItemRspVO {
    private Long id;
    private String name;
    /** 当前版本先返回 0，字段保留给前端展示和后续统计扩展。 */
    private Long noteCount;
}
