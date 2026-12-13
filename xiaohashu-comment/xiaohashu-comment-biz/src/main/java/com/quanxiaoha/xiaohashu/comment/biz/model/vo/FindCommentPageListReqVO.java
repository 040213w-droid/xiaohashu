package com.quanxiaoha.xiaohashu.comment.biz.model.vo;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 评论一级列表分页请求。 */
@Data
public class FindCommentPageListReqVO {
    @NotNull(message = "笔记 ID 不能为空")
    private Long noteId;
    @NotNull(message = "页码不能为空")
    private Integer pageNo = 1;
}
