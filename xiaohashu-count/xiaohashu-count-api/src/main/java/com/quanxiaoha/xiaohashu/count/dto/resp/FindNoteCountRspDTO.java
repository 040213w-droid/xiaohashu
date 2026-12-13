package com.quanxiaoha.xiaohashu.count.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 单篇笔记的点赞、收藏、评论计数。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FindNoteCountRspDTO {
    private Long noteId;
    private Long likeTotal;
    private Long collectTotal;
    private Long commentTotal;
}
