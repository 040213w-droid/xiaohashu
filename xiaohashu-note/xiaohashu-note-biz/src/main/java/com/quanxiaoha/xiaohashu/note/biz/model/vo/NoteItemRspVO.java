package com.quanxiaoha.xiaohashu.note.biz.model.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 个人主页中的笔记卡片数据。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoteItemRspVO {
    /** 前端卡片统一使用 id；Java 内仍保留 noteId 以表达字段含义。 */
    @JsonProperty("id")
    private Long noteId;
    private Integer type;
    private String cover;
    private String videoUri;
    private String title;
    private Long creatorId;
    private String nickname;
    private String avatar;
    private String likeTotal;
    private Boolean isLiked;
}
