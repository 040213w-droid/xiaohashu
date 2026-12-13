package com.quanxiaoha.xiaohashu.comment.biz.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 评论热度值计算。
 *
 * <p>教程最终公式仅由点赞数和回复数构成，不包含时间衰减。</p>
 *
 * @author 犬小哈
 */
public class HeatCalculator {

    /** 点赞权重 70%。 */
    private static final double LIKE_WEIGHT = 0.7;
    /** 回复权重 30%。 */
    private static final double REPLY_WEIGHT = 0.3;

    private HeatCalculator() {
    }

    /**
     * 计算热度：点赞数 × 70% + 回复数 × 30%。
     */
    public static BigDecimal calculateHeat(long likeCount, long replyCount) {
        BigDecimal likeWeight = new BigDecimal(LIKE_WEIGHT);
        BigDecimal replyWeight = new BigDecimal(REPLY_WEIGHT);
        BigDecimal likeCountBD = new BigDecimal(likeCount);
        BigDecimal replyCountBD = new BigDecimal(replyCount);
        BigDecimal heat = likeCountBD.multiply(likeWeight).add(replyCountBD.multiply(replyWeight));
        return heat.setScale(2, RoundingMode.HALF_UP);
    }
}
