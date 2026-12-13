package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 发现页笔记分页参数。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscoverNoteListReqVO {
    /** 0 或 null 代表“全部”频道。 */
    private Long channelId;

    @Min(value = 1, message = "页码不能小于 1")
    private Integer pageNo;
}
