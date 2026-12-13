package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 发布笔记时的话题搜索参数。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopicListReqVO {
    private String keyword;
}
