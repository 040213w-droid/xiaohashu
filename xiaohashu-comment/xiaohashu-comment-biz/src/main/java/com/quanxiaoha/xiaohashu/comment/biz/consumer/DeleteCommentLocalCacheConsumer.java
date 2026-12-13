package com.quanxiaoha.xiaohashu.comment.biz.consumer;

import com.quanxiaoha.xiaohashu.comment.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.comment.biz.service.CommentService;
import jakarta.annotation.Resource;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/** 广播清理本地缓存，确保集群中每个评论服务实例都不会返回已删除评论。 */
@Component
@RocketMQMessageListener(topic = MQConstants.TOPIC_DELETE_COMMENT_LOCAL_CACHE,
        consumerGroup = "xiaohashu_comment_local_cache_group", messageModel = MessageModel.BROADCASTING)
public class DeleteCommentLocalCacheConsumer implements RocketMQListener<String> {
    @Resource private CommentService commentService;
    @Override public void onMessage(String body) { commentService.deleteCommentLocalCache(Long.valueOf(body)); }
}
