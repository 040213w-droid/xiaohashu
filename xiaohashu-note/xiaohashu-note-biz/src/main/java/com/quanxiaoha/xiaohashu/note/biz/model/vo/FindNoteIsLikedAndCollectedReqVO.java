package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 查询当前用户是否点赞、收藏笔记的入参。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindNoteIsLikedAndCollectedReqVO {
    @NotNull(message = "笔记 ID 不能为空")
    private Long noteId;
}
