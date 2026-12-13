package com.quanxiaoha.xiaohashu.comment.biz.consumer;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.comment.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentDO;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentLikeDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.model.bo.CommentBO;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.DeleteCommentMqDTO;
import com.quanxiaoha.xiaohashu.comment.biz.rpc.KeyValueRpcService;
import com.quanxiaoha.xiaohashu.comment.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.CountPublishCommentMqDTO;
import jakarta.annotation.Resource;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.redis.core.RedisTemplate;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.support.MessageBuilder;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

/** 评论删除消费者：一级评论连同全部二级评论一起清理，保证关系数据不残留。 */
@Component
@RocketMQMessageListener(topic = MQConstants.TOPIC_DELETE_COMMENT,
        consumerGroup = "xiaohashu_comment_delete_group")
public class DeleteCommentConsumer implements RocketMQListener<String> {
    @Resource private CommentDOMapper commentDOMapper;
    @Resource private CommentLikeDOMapper commentLikeDOMapper;
    @Resource private KeyValueRpcService keyValueRpcService;
    @Resource private RedisTemplate<String, Object> redisTemplate;
    @Resource private RocketMQTemplate rocketMQTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onMessage(String body) {
        //首先查询根评论
        DeleteCommentMqDTO message = JsonUtils.parseObject(body, DeleteCommentMqDTO.class);
        if (message == null || message.getCommentId() == null) return;
        CommentDO root = commentDOMapper.selectByPrimaryKey(message.getCommentId());
        if (root == null) return;

        //一级评论删除逻辑：
        List<Long> ids = new ArrayList<>();
        ids.add(root.getId());
        if (root.getLevel() != null && root.getLevel() == 1) {
            List<Long> children = commentDOMapper.selectChildIds(root.getId());
            if (children != null) ids.addAll(children);
        } else {
            // 二级评论可能形成回复链，逐层查询全部后代，避免留下悬空回复。
            List<Long> frontier = List.of(root.getId());
            while (!frontier.isEmpty()) {
                List<Long> next = commentDOMapper.selectIdsByReplyCommentIds(frontier);
                if (next == null || next.isEmpty()) break;
                ids.addAll(next);
                frontier = next;
            }
        }
        List<CommentDO> rows = commentDOMapper.selectByCommentIds(ids);
        if (rows != null) for (CommentDO row : rows) {
            // 复用 KV 删除逻辑，正文为空的评论会自动跳过。
            CommentBO bo = CommentBO.builder().noteId(root.getNoteId()).contentUuid(row.getContentUuid())
                    .isContentEmpty(row.getIsContentEmpty())
                    .createTime(row.getCreateTime() == null ? null : row.getCreateTime().toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime())
                    .build();
            keyValueRpcService.deleteCommentContent(bo);
        }
        commentLikeDOMapper.deleteByCommentIds(ids);
        commentDOMapper.deleteByIds(ids);

        Long parentId = root.getLevel() != null && root.getLevel() == 2 ? root.getParentId() : null;
        if (parentId != null) {
            CommentDO parent = commentDOMapper.selectByPrimaryKey(parentId);
            if (parent != null && ids.contains(parent.getFirstReplyCommentId())) {
                CommentDO earliest = commentDOMapper.selectEarliestByParentId(parentId);
                commentDOMapper.updateFirstReplyCommentId(parentId, earliest == null ? 0L : earliest.getId());
                if (earliest == null) {
                    // 已经没有二级评论，删除“已存在最早回复”的 Redis 标识。
                    redisTemplate.delete(RedisKeyConstants.buildHaveFirstReplyCommentKey(parentId));
                }
            }
        }

        // 教程缓存直接在删除链路中处理：删除列表 ZSet、详情 String 和计数 Hash。
        String redisZSetKey = root.getLevel() != null && root.getLevel() == 1
                ? RedisKeyConstants.buildCommentListKey(root.getNoteId())
                : RedisKeyConstants.buildChildCommentListKey(parentId);
        redisTemplate.opsForZSet().remove(redisZSetKey, ids.toArray());
        ids.forEach(id -> redisTemplate.delete(List.of(
                RedisKeyConstants.buildCommentDetailKey(id),
                RedisKeyConstants.buildCommentCountKey(id))));
        if (root.getLevel() != null && root.getLevel() == 1) {
            redisTemplate.delete(RedisKeyConstants.buildChildCommentListKey(root.getId()));
        } else if (parentId != null) {
            redisTemplate.delete(RedisKeyConstants.buildCommentDetailKey(parentId));
            rocketMQTemplate.convertAndSend(MQConstants.TOPIC_DELETE_COMMENT_LOCAL_CACHE, parentId.toString());
        }
        // 广播给所有评论服务实例，删除各自 JVM 内的 Caffeine 缓存。
        ids.forEach(id -> rocketMQTemplate.convertAndSend(MQConstants.TOPIC_DELETE_COMMENT_LOCAL_CACHE, id.toString()));
        CountPublishCommentMqDTO countMessage = CountPublishCommentMqDTO.builder()
                .noteId(root.getNoteId()).commentId(root.getId()).level((int) root.getLevel())
                .parentId(root.getParentId()).delta(-ids.size()).build();
        rocketMQTemplate.syncSend(MQConstants.TOPIC_COUNT_NOTE_COMMENT,
                MessageBuilder.withPayload(JsonUtils.toJsonString(List.of(countMessage))).build());
    }

}
