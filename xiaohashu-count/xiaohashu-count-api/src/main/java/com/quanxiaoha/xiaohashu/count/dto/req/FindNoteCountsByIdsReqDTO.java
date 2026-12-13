package com.quanxiaoha.xiaohashu.count.dto.req;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 批量查询笔记计数入参。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindNoteCountsByIdsReqDTO {
    @NotNull(message = "笔记 ID 集合不能为空")
    @Size(min = 1, max = 20, message = "笔记 ID 集合大小必须在 1 到 20 之间")
    private List<Long> noteIds;
}
