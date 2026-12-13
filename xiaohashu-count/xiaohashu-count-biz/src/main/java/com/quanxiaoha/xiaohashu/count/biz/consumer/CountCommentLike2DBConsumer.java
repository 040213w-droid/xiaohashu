package com.quanxiaoha.xiaohashu.count.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import com.google.common.util.concurrent.RateLimiter;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.count.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.count.biz.domain.mapper.CommentDOMapper;
import com.quanxiaoha.xiaohashu.count.biz.model.dto.AggregationCountLikeUnlikeCommentMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

import java.util.List;

/** 评论点赞计数批量写库消费者。 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_COUNT_COMMENT_LIKE_2_DB,
        topic = MQConstants.TOPIC_COUNT_COMMENT_LIKE_2_DB)
public class CountCommentLike2DBConsumer implements RocketMQListener<String> {

    @Resource
    private CommentDOMapper commentDOMapper;
    /** 每秒创建 5000 个令牌，用于落库削峰。 */
    private final RateLimiter rateLimiter = RateLimiter.create(5000);

    @Override
    public void onMessage(String body) {
        rateLimiter.acquire();
        List<AggregationCountLikeUnlikeCommentMqDTO> countList =
                JsonUtils.parseList(body, AggregationCountLikeUnlikeCommentMqDTO.class);
        if (CollUtil.isNotEmpty(countList)) {
            countList.forEach(item -> commentDOMapper.updateLikeTotalByCommentId(
                    item.getCount(), item.getCommentId()));
        }
    }
}
