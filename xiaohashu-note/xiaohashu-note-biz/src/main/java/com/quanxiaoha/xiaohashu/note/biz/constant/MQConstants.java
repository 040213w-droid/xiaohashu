package com.quanxiaoha.xiaohashu.note.biz.constant;

/**
 * @description: 笔记服务 MQ Topic 与 Tag 常量
 **/
public interface MQConstants {

    /**
     * Topic 主题：删除笔记本地缓存
     */
    String TOPIC_DELETE_NOTE_LOCAL_CACHE = "DeleteNoteLocalCacheTopic";


    /**
     * Topic 主题：延迟双删 Redis 笔记缓存
     */
    String TOPIC_DELAY_DELETE_NOTE_REDIS_CACHE = "DelayDeleteNoteRedisCacheTopic";

    /** Topic：延迟删除个人主页已发布笔记列表缓存。 */
    String TOPIC_DELAY_DELETE_PUBLISHED_NOTE_LIST_CACHE = "DelayDeletePublishedNoteListCacheTopic";

    /** Topic：发布有正文笔记的事务消息。 */
    String TOPIC_PUBLISH_NOTE_TRANSACTION = "PublishNoteTransactionTopic";

    /**
     * Topic：点赞或取消点赞笔记。
     */
    String TOPIC_LIKE_OR_UNLIKE = "LikeUnlikeTopic";

    String TAG_LIKE = "Like";

    String TAG_UNLIKE = "Unlike";

    /** Topic：计数 - 笔记收藏数。 */
    String TOPIC_COUNT_NOTE_COLLECT = "CountNoteCollectTopic";

    /**
     * Topic: 收藏、取消收藏共用一个
     */
    String TOPIC_COLLECT_OR_UN_COLLECT = "CollectUnCollectTopic";

    /**
     * Tag 标签：收藏
     */
    String TAG_COLLECT = "Collect";

    /**
     * Tag 标签：取消收藏
     */
    String TAG_UN_COLLECT = "UnCollect";

    /** Topic：笔记发布、删除操作。 */
    String TOPIC_NOTE_OPERATE = "NoteOperateTopic";

    /** Tag：发布笔记。 */
    String TAG_NOTE_PUBLISH = "publishNote";

    /** Tag：删除笔记。 */
    String TAG_NOTE_DELETE = "deleteNote";




}

