package com.quanxiaoha.xiaohashu.count.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import com.google.common.util.concurrent.RateLimiter;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.count.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.count.biz.domain.mapper.UserCountDOMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/** 用户获得收藏数批量落库消费者。 */
@Component
@Slf4j
@RocketMQMessageListener(
        consumerGroup = "xiaohashu_group_" + MQConstants.TOPIC_COUNT_USER_COLLECT_2_DB,
        topic = MQConstants.TOPIC_COUNT_USER_COLLECT_2_DB
)
public class CountUserCollect2DBConsumer implements RocketMQListener<String> {

    private static final RateLimiter RATE_LIMITER = RateLimiter.create(5000);

    @Resource
    private UserCountDOMapper userCountDOMapper;

    @Override
    public void onMessage(String body) {
        RATE_LIMITER.acquire();
        Map<Long, Integer> countMap;
        try {
            countMap = JsonUtils.parseMap(body, Long.class, Integer.class);
        } catch (Exception exception) {
            log.error("==> 解析用户收藏计数消息失败: {}", body, exception);
            return;
        }
        if (CollUtil.isNotEmpty(countMap)) {
            countMap.forEach((userId, count) ->
                    userCountDOMapper.insertOrUpdateCollectTotalByUserId(count, userId));
        }
    }
}
