package com.quanxiaoha.xiaohashu.data.align.constant;

/**
 * @description: MQ 常量
 **/
public interface MQConstants {

    /** Topic：点赞、取消点赞笔记。 */
    String TOPIC_LIKE_OR_UNLIKE = "LikeUnlikeTopic";

    /** Topic：笔记收藏数。 */
    String TOPIC_COUNT_NOTE_COLLECT = "CountNoteCollectTopic";

    /** Topic：笔记发布、删除操作。 */
    String TOPIC_NOTE_OPERATE = "NoteOperateTopic";

    /** Topic：关注、取关操作。 */
    String TOPIC_COUNT_FOLLOWING = "CountFollowingTopic";

}


