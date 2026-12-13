package com.quanxiaoha.xiaohashu.count.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 笔记发布、删除计数消息。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoteOperateMqDTO {
    private Long creatorId;
    private Long noteId;
    /** 0：删除；1：发布。 */
    private Integer type;
}
