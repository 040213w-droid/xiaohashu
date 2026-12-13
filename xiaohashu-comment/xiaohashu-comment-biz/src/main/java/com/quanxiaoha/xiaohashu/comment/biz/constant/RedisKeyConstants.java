package com.quanxiaoha.xiaohashu.comment.biz.constant;

/** 评论服务 Redis Key 统一入口，避免业务代码中散落字符串。 */
public final class RedisKeyConstants {
    public static final String FIELD_COMMENT_TOTAL = "commentTotal";
    public static final String FIELD_CHILD_COMMENT_TOTAL = "childCommentTotal";
    public static final String FIELD_LIKE_TOTAL = "likeTotal";

    private RedisKeyConstants() {}

    public static String buildNoteCommentTotalKey(Long noteId) { return "count:note:" + noteId; }
    public static String buildCommentCountKey(Long commentId) { return "count:comment:" + commentId; }
    public static String buildCommentListKey(Long noteId) { return "comment:list:" + noteId; }
    public static String buildChildCommentListKey(Long parentId) { return "comment:childList:" + parentId; }
    public static String buildCommentDetailKey(Object commentId) { return "comment:detail:" + commentId; }
    public static String buildBloomUserCommentLikeKey(Long userId) { return "bloom:comment:like:" + userId; }

    /**
     * 一级评论是否已经写入最早回复 ID 的标识 Key。
     * 命中该 Key 时无需再次查询数据库，避免热门评论被频繁回复时反复回源。
     */
    public static String buildHaveFirstReplyCommentKey(Long commentId) {
        return "comment:havaFirstReplyCommentId:" + commentId;
    }
}
