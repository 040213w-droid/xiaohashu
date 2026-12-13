package com.quanxiaoha.xiaohashu.kv.biz.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** KV 消费者只关心正文 UUID 和正文，其他消息字段可由 Jackson 忽略。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublishNoteDTO {
    private String contentUuid;
    private String content;
}
