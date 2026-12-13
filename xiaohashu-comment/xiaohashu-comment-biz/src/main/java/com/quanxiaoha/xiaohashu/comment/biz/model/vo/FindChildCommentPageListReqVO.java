package com.quanxiaoha.xiaohashu.comment.biz.model.vo;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
/** 二级评论分页请求。 */
@Data
public class FindChildCommentPageListReqVO { @NotNull private Long parentId; @NotNull private Integer pageNo = 1; }
