package com.quanxiaoha.xiaohashu.note.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 笔记发布、删除 MQ 消息体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoteOperateMqDTO {
    /** 笔记发布者 ID。 */
    private Long creatorId;
    private Long noteId;
    /** 0：删除；1：发布。 */
    private Integer type;
}
