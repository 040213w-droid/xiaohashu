package com.quanxiaoha.xiaohashu.count.biz.constant;
/**
 * @author: 犬小哈
 * @date: 2024/8/10 13:21
 * @version: v1.0.0
 * @description: MQ 常量
 **/
public interface MQConstants {

    /** 评论发布计数主题。 */
    String TOPIC_COUNT_NOTE_COMMENT = "CountNoteCommentTopic";

    /** Topic：通知评论服务重新计算一级评论热度。 */
    String TOPIC_COMMENT_HEAT_UPDATE = "CommentHeatUpdateTopic";

    /** Topic：点赞、取消点赞评论。 */
    String TOPIC_COMMENT_LIKE_OR_UNLIKE = "CommentLikeUnlikeTopic";

    /** Topic：将聚合后的评论点赞数批量写入 MySQL。 */
    String TOPIC_COUNT_COMMENT_LIKE_2_DB = "CountCommentLike2DBTTopic";

    /**
     * Topic: 关注数计数
     */
    String TOPIC_COUNT_FOLLOWING = "CountFollowingTopic";

    /**
     * Topic: 粉丝数计数
     */
    String TOPIC_COUNT_FANS = "CountFansTopic";

    /**
     * Topic: 粉丝数计数入库
     */
    String TOPIC_COUNT_FANS_2_DB = "CountFans2DBTopic";
    /**
     * Topic: 粉丝数计数入库
     */
    String TOPIC_COUNT_FOLLOWING_2_DB = "CountFollowing2DBTopic";

    /**
     * Topic: 点赞、取消点赞笔记
     */
    String TOPIC_LIKE_OR_UNLIKE = "LikeUnlikeTopic";


    /**
     * Topic: 计数 - 笔记点赞数落库
     */
    String TOPIC_COUNT_NOTE_LIKE_2_DB = "CountNoteLike2DBTTopic";

    /** Topic：笔记作者获得的点赞数落库。 */
    String TOPIC_COUNT_USER_LIKE_2_DB = "CountUserLike2DBTopic";

    /** Topic：笔记收藏数聚合。 */
    String TOPIC_COUNT_NOTE_COLLECT = "CountNoteCollectTopic";

    /** Topic：笔记收藏数落库。 */
    String TOPIC_COUNT_NOTE_COLLECT_2_DB = "CountNoteCollect2DBTopic";

    /** Topic：笔记作者获得的收藏数落库。 */
    String TOPIC_COUNT_USER_COLLECT_2_DB = "CountUserCollect2DBTopic";

    /** Topic：笔记发布、删除操作。 */
    String TOPIC_NOTE_OPERATE = "NoteOperateTopic";

    String TAG_NOTE_PUBLISH = "publishNote";

    String TAG_NOTE_DELETE = "deleteNote";

}

