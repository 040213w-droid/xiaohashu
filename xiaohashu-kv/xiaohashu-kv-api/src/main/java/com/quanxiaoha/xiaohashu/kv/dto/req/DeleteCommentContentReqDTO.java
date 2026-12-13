package com.quanxiaoha.xiaohashu.kv.dto.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 删除 Cassandra 评论正文的完整主键。 */
@Data
public class DeleteCommentContentReqDTO {
    @NotNull private Long noteId;
    @NotBlank private String yearMonth;
    @NotBlank private String contentId;
}
