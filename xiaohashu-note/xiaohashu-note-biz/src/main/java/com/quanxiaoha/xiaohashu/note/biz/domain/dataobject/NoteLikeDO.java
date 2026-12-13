package com.quanxiaoha.xiaohashu.note.biz.domain.dataobject;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 笔记点赞记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoteLikeDO {
    private Long id;
    private Long userId;
    private Long noteId;
    private LocalDateTime createTime;
    private Integer status;
}
