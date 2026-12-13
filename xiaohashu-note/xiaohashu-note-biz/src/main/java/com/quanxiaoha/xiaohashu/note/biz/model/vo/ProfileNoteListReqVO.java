package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 个人主页笔记分页参数。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileNoteListReqVO {
    /** 1=发布，2=收藏，3=点赞。 */
    @NotNull(message = "列表类型不能为空")
    @Min(value = 1, message = "列表类型不正确")
    @Max(value = 3, message = "列表类型不正确")
    private Integer type;

    @NotNull(message = "用户 ID 不能为空")
    private Long userId;

    @Min(value = 1, message = "页码不能小于 1")
    private Integer pageNo;
}
