package com.quanxiaoha.xiaohashu.data.align.model.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

import java.time.LocalDateTime;

/** 收藏或取消收藏笔记的 MQ 消息。 */
@Data
public class CollectUnCollectNoteMqDTO {
    private Long userId;
    private Long noteId;
    @JsonAlias("noteCreatorId")
    private Long creatorId;
    /** 0 表示取消收藏，1 表示收藏。 */
    private Integer type;
    private LocalDateTime createTime;
}
