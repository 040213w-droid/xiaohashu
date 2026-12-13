package com.quanxiaoha.xiaohashu.kv.dto.req;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 批量查询评论正文请求。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchFindCommentContentReqDTO {
    @NotNull(message = "笔记 ID 不能为空")
    private Long noteId;
    @NotEmpty(message = "评论正文 Key 不能为空")
    @Valid
    private List<FindCommentContentReqDTO> commentContentKeys;
}
