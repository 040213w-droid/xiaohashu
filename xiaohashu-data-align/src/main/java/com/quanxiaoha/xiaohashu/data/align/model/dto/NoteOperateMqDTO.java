package com.quanxiaoha.xiaohashu.data.align.model.dto;

import lombok.Data;

/** 笔记发布或删除操作的 MQ 消息。 */
@Data
public class NoteOperateMqDTO {
    /** 笔记发布者 ID。 */
    private Long creatorId;
    /** 笔记 ID。 */
    private Long noteId;
    /** 0 表示删除，1 表示发布。 */
    private Integer type;
}
