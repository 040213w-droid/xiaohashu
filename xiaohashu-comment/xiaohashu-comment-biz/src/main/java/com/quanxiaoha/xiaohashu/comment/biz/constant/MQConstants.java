package com.quanxiaoha.xiaohashu.comment.biz.constant;

/**
 * @author: 犬小哈
 * @date: 2024/8/10 13:21
 * @version: v1.0.0
 * @description: MQ 常量
 **/
public interface MQConstants {

    /**
     * Topic: 评论发布
     */
    String TOPIC_PUBLISH_COMMENT = "PublishCommentTopic";

    /** 计数服务：笔记评论总数与二级评论总数。 */
    String TOPIC_COUNT_NOTE_COMMENT = "CountNoteCommentTopic";

    /** 评论点赞、取消点赞操作消息。 */
    String TOPIC_COMMENT_LIKE_OR_UNLIKE = "CommentLikeUnlikeTopic";
    /** 评论删除消息。 */
    String TOPIC_DELETE_COMMENT = "DeleteCommentTopic";
    /** Topic：评论热度值更新。 */
    String TOPIC_COMMENT_HEAT_UPDATE = "CommentHeatUpdateTopic";
    /** 广播删除每个评论服务实例中的 Caffeine 本地缓存。 */
    String TOPIC_DELETE_COMMENT_LOCAL_CACHE = "DeleteCommentLocalCacheTopic";

}


