package com.quanxiaoha.xiaohashu.data.align.constant;

/** Redis 中计数缓存与日增量布隆过滤器的 Key。 */
public final class RedisKeyConstants {

    private RedisKeyConstants() {
    }

    /**
     * 布隆过滤器：日增量变更数据，用户笔记点赞，取消点赞 前缀
     */
    public static final String BLOOM_TODAY_NOTE_LIKE_NOTE_ID_LIST_KEY = "bloom:dataAlign:note:like:noteIds:";
    public static final String BLOOM_TODAY_NOTE_LIKE_USER_ID_LIST_KEY = "bloom:dataAlign:note:like:userIds:";
    public static final String BLOOM_TODAY_NOTE_COLLECT_NOTE_ID_LIST_KEY = "bloom:dataAlign:note:collect:noteIds:";
    public static final String BLOOM_TODAY_NOTE_COLLECT_USER_ID_LIST_KEY = "bloom:dataAlign:note:collect:userIds:";
    public static final String BLOOM_TODAY_USER_NOTE_OPERATOR_LIST_KEY = "bloom:dataAlign:user:note:operators:";
    public static final String BLOOM_TODAY_USER_FOLLOW_LIST_KEY = "bloom:dataAlign:user:follows:";
    public static final String BLOOM_TODAY_USER_FANS_LIST_KEY = "bloom:dataAlign:user:fans:";

    public static final String USER_COUNT_KEY_PREFIX = "count:user:";
    public static final String NOTE_COUNT_KEY_PREFIX = "count:note:";
    public static final String FIELD_FANS_TOTAL = "fansTotal";
    public static final String FIELD_FOLLOWING_TOTAL = "followingTotal";
    public static final String FIELD_NOTE_TOTAL = "noteTotal";
    public static final String FIELD_LIKE_TOTAL = "likeTotal";
    public static final String FIELD_COLLECT_TOTAL = "collectTotal";


    /**
     * 构建完整的布隆过滤器：日增量变更数据，用户笔记点赞，取消点赞 KEY
     * @param date
     * @return
     */
    public static String buildBloomUserNoteLikeNoteIdListKey(String date) {
        return BLOOM_TODAY_NOTE_LIKE_NOTE_ID_LIST_KEY + date;
    }

    public static String buildBloomUserNoteLikeUserIdListKey(String date) {
        return BLOOM_TODAY_NOTE_LIKE_USER_ID_LIST_KEY + date;
    }

    public static String buildBloomNoteCollectNoteIdListKey(String date) {
        return BLOOM_TODAY_NOTE_COLLECT_NOTE_ID_LIST_KEY + date;
    }

    public static String buildBloomNoteCollectUserIdListKey(String date) {
        return BLOOM_TODAY_NOTE_COLLECT_USER_ID_LIST_KEY + date;
    }

    public static String buildBloomUserNoteOperatorListKey(String date) {
        return BLOOM_TODAY_USER_NOTE_OPERATOR_LIST_KEY + date;
    }

    public static String buildBloomUserFollowListKey(String date) {
        return BLOOM_TODAY_USER_FOLLOW_LIST_KEY + date;
    }

    public static String buildBloomUserFansListKey(String date) {
        return BLOOM_TODAY_USER_FANS_LIST_KEY + date;
    }

    public static String buildUserCountKey(Long userId) {
        return USER_COUNT_KEY_PREFIX + userId;
    }

    public static String buildNoteCountKey(Long noteId) {
        return NOTE_COUNT_KEY_PREFIX + noteId;
    }

}
