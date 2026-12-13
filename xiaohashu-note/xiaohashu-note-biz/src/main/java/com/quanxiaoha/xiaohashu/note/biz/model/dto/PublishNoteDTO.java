package com.quanxiaoha.xiaohashu.note.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 事务消息载体：同时包含 MySQL 元数据和 Cassandra 正文。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublishNoteDTO {
    private Long id;
    private String title;
    private Boolean isContentEmpty;
    private Long creatorId;
    private Long topicId;
    private String topicName;
    private Boolean isTop;
    private Integer type;
    private String imgUris;
    private String videoUri;
    private Integer visible;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer status;
    private String contentUuid;
    private String content;
}
