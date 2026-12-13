package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 个人主页已发布笔记游标分页入参。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindPublishedNoteListReqVO {
    @NotNull(message = "用户 ID 不能为空")
    private Long userId;
    /** 上一页最后一条笔记 ID；为空表示第一页。 */
    private Long cursor;
}
