package com.quanxiaoha.xiaohashu.note.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 笔记收藏记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoteCollectionDO {
    private Long id;
    private Long userId;
    private Long noteId;
    private LocalDateTime createTime;
    /** 0：已取消收藏；1：收藏有效。 */
    private Integer status;
}
