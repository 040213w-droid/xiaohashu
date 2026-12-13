package com.quanxiaoha.xiaohashu.comment.biz.service.impl;

import com.google.common.base.Preconditions;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.quanxiaoha.framework.context.LoginUserContextHolder;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.comment.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.PublishCommentMqDTO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.PublishCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindCommentItemRspVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindCommentPageListReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.LikeUnlikeCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.LikeUnlikeCommentMqDTO;
import com.quanxiaoha.xiaohashu.comment.biz.model.dto.DeleteCommentMqDTO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.DeleteCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindChildCommentPageListReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.domain.dataobject.CommentDO;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.domain.mapper.CommentLikeDOMapper;
import com.quanxiaoha.xiaohashu.comment.biz.rpc.KeyValueRpcService;
import com.quanxiaoha.xiaohashu.comment.biz.rpc.UserRpcService;
import com.quanxiaoha.framework.common.response.PageResponse;
import com.quanxiaoha.framework.common.constant.DateConstants;
import com.quanxiaoha.framework.common.util.DateUtils;
import com.quanxiaoha.xiaohashu.kv.dto.req.FindCommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.rsp.FindCommentContentRspDTO;
import com.quanxiaoha.xiaohashu.user.dto.resp.FindUserByIdRspDTO;
import com.quanxiaoha.xiaohashu.comment.biz.retry.SendMqRetryHelper;
import com.quanxiaoha.xiaohashu.comment.biz.rpc.DistributedIdGeneratorRpcService;
import com.quanxiaoha.xiaohashu.comment.biz.service.CommentService;
import com.quanxiaoha.xiaohashu.comment.biz.constant.RedisKeyConstants;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * @author: 犬小哈
 * @date: 2024/4/7 15:41
 * @version: v1.0.0
 * @description: 评论业务
 **/
@Service
@Slf4j
public class CommentServiceImpl implements CommentService {

    /** 教程 24.8：评论详情的 Caffeine 本地缓存。 */
    private static final Cache<Long, String> LOCAL_CACHE = Caffeine.newBuilder()
            .initialCapacity(10_000)
            .maximumSize(10_000)
            .expireAfterWrite(Duration.ofHours(1))
            .build();


    @Resource
    private RocketMQTemplate rocketMQTemplate;

    @Resource
    private SendMqRetryHelper sendMqRetryHelper;


    @Resource
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;

    @Resource
    private CommentDOMapper commentDOMapper;
    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private UserRpcService userRpcService;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private CommentLikeDOMapper commentLikeDOMapper;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    /**
     * 发布评论
     *
     * @param publishCommentReqVO
     * @return
     */
    @Override
    public Response<?> publishComment(PublishCommentReqVO publishCommentReqVO) {

        // 评论正文
        String content = publishCommentReqVO.getContent();
        // 附近图片
        String imageUrl = publishCommentReqVO.getImageUrl();

        // 评论内容和图片不能同时为空
        Preconditions.checkArgument(StringUtils.isNotBlank(content) || StringUtils.isNotBlank(imageUrl),
                "评论正文和图片不能同时为空");

        // 发布者 ID
        Long creatorId = LoginUserContextHolder.getUserId();

        // 回复评论时先在入口层做快速校验，避免无效消息进入 MQ。
        Long replyCommentId = publishCommentReqVO.getReplyCommentId();
        if (replyCommentId != null && replyCommentId != 0L) {
            CommentDO replyComment = commentDOMapper.selectByPrimaryKey(replyCommentId);
            Preconditions.checkArgument(replyComment != null, "回复的评论不存在");
            Preconditions.checkArgument(Objects.equals(replyComment.getNoteId(), publishCommentReqVO.getNoteId()),
                    "回复评论不属于当前笔记");
        }

        // RPC: 调用分布式 ID 生成服务，生成评论 ID
        String commentId = distributedIdGeneratorRpcService.generateCommentId();

        // 发送 MQ
        // 构建消息体 DTO
        PublishCommentMqDTO publishCommentMqDTO = PublishCommentMqDTO.builder()
                // 评论 ID 必须随 MQ 一起传递，消费者才能使用同一个业务主键幂等落库。
                .commentId(Long.valueOf(commentId))
                .noteId(publishCommentReqVO.getNoteId())
                .content(content)
                .imageUrl(imageUrl)
                .replyCommentId(replyCommentId)
                .createTime(LocalDateTime.now())
                .creatorId(creatorId)
                .build();

        // 发送 MQ (包含重试机制)
        sendMqRetryHelper.asyncSend(MQConstants.TOPIC_PUBLISH_COMMENT, JsonUtils.toJsonString(publishCommentMqDTO));

        return Response.success();
    }


    /**
     * 点赞
     * @param reqVO
     * @return
     */
    @Override
    public Response<?> likeComment(LikeUnlikeCommentReqVO reqVO) {
        return sendLikeMessage(reqVO.getCommentId(), 1);
    }

    @Override
    public Response<?> unlikeComment(LikeUnlikeCommentReqVO reqVO) {
        return sendLikeMessage(reqVO.getCommentId(), 0);
    }

    @Override
    public Response<?> deleteComment(DeleteCommentReqVO reqVO) {
        Long userId = LoginUserContextHolder.getUserId();
        CommentDO comment = commentDOMapper.selectByPrimaryKey(reqVO.getCommentId());
        Preconditions.checkArgument(comment != null, "评论不存在");
        Preconditions.checkArgument(Objects.equals(comment.getUserId(), userId), "只能删除自己的评论");
        // 删除采用消息异步级联，接口快速返回，避免正文 RPC 拖慢用户请求。
        sendMqRetryHelper.asyncSend(MQConstants.TOPIC_DELETE_COMMENT,
                JsonUtils.toJsonString(new DeleteCommentMqDTO(reqVO.getCommentId())));
        return Response.success();
    }

    @Override
    public PageResponse<FindCommentItemRspVO> findChildCommentPageList(FindChildCommentPageListReqVO reqVO) {
        long pageSize = 6L;
        Long parentId = reqVO.getParentId();
        String countKey = RedisKeyConstants.buildCommentCountKey(parentId);
        Object cachedTotal = redisTemplate.opsForHash().get(countKey, RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL);
        long total = cachedTotal == null ? Optional.ofNullable(commentDOMapper.selectChildTotal(parentId)).orElse(0L)
                : ((Number) cachedTotal).longValue();
        if (cachedTotal == null) cacheCount(countKey, RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL, total);
        if (total == 0) return PageResponse.success(List.of(), reqVO.getPageNo(), 0, pageSize);

        // 最早的一条二级评论已经随一级评论展示，因此分页从下一条开始。
        long offset = PageResponse.getOffset(reqVO.getPageNo(), pageSize) + 1;
        if (!hasChildCommentList(parentId)) {
            initChildCommentList(parentId,
                    commentDOMapper.selectChildPageList(parentId, 0, 60));
        }
        List<Long> cachedIds = findChildCommentIds(parentId, offset, pageSize);
        if (!cachedIds.isEmpty()) {
            Map<Long, FindCommentItemRspVO> cached = findDetails(cachedIds, false);
            List<Long> missing = cachedIds.stream().filter(id -> !cached.containsKey(id)).toList();
            if (!missing.isEmpty()) loadCommentVOs(commentDOMapper.selectByCommentIds(missing), false)
                    .forEach(vo -> cached.put(vo.getCommentId(), vo));
            List<FindCommentItemRspVO> result = cachedIds.stream().map(cached::get).filter(Objects::nonNull).toList();
            refreshLikeTotals(result);
            return PageResponse.success(result, reqVO.getPageNo(), total, pageSize);
        }
        List<FindCommentItemRspVO> result = loadCommentVOs(
                commentDOMapper.selectChildPageList(parentId, offset, pageSize), false);
        return PageResponse.success(result, reqVO.getPageNo(), total, pageSize);
    }

    /** 点赞接口只负责快速校验并投递消息，点赞表和 like_total 由消费者批量落库。 */
    private Response<?> sendLikeMessage(Long commentId, int type) {
        Long userId = LoginUserContextHolder.getUserId();
        Preconditions.checkArgument(userId != null, "请先登录");
        Preconditions.checkArgument(commentDOMapper.selectByPrimaryKey(commentId) != null, "评论不存在");

        //Bloom 检查
        if (type == 1) {
            // Bloom 不存在时先查询数据库确认，并在异步线程中初始化该用户的历史点赞数据。
            //-1:该用户的 Bloom Key 不存在，还没有初始化,  1:Bloom 判断该评论可能存在,  0:Bloom 明确判断该评论不存在

            long bloomState = bloomState(userId, commentId);


            if (bloomState == -1L) {
                Preconditions.checkArgument(commentLikeDOMapper.selectByUserIdAndCommentId(userId, commentId) == null,
                        "您已经点赞过该评论");
                threadPoolTaskExecutor.submit(() -> initCommentLikeBloom(userId));
            } else if (bloomState == 1L) {
                // Bloom 命中可能是误判，仍需查询数据库进行最终确认。
                Preconditions.checkArgument(commentLikeDOMapper.selectByUserIdAndCommentId(userId, commentId) == null,
                        "您已经点赞过该评论");
            }
            addCommentLikeToBloom(userId, commentId);
        } else {
            // 取消点赞属于有前置状态的操作：从未点赞时直接拒绝，不能发送无意义 MQ。
            Preconditions.checkArgument(commentLikeDOMapper.selectByUserIdAndCommentId(userId, commentId) != null,
                    "您还未点赞该评论");
        }

        LikeUnlikeCommentMqDTO dto = LikeUnlikeCommentMqDTO.builder()
                .commentId(commentId)
                .userId(userId)
                // 三元运算符 条件 ? 条件成立时的值 : 条件不成立时的值
                .id(type == 1 ? Long.parseLong(distributedIdGeneratorRpcService.generateCommentId()) : null)
                .type(type)
                .createTime(LocalDateTime.now())
                .build();

        //确定 RocketMQ Tag
        String tag = type == 1 ? "Like" : "Unlike";
        // 同一用户使用同一个分区键，保证其点赞、取消点赞消息按顺序消费。
        rocketMQTemplate.syncSendOrderly(MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE + ":" + tag,
                MessageBuilder.withPayload(JsonUtils.toJsonString(dto)).build(), userId.toString());
        return Response.success();
    }

    /**
     * @return -1：Bloom Key 不存在；0：一定不存在；1：可能存在。
     */
    private long bloomState(Long userId, Long commentId) {
        try {
            DefaultRedisScript<Long> script = new DefaultRedisScript<>(
                    "if redis.call('EXISTS', KEYS[1]) == 0 then return -1 else return redis.call('BF.EXISTS', KEYS[1], ARGV[1]) end",
                    Long.class);
            Long result = redisTemplate.execute(script,
                    Collections.singletonList(RedisKeyConstants.buildBloomUserCommentLikeKey(userId)), commentId);
            return result == null ? -1L : result;
        } catch (Exception ignored) {
            // 本地 Redis 未安装 RedisBloom 时回退数据库校验，不影响核心点赞链路。
            return commentLikeDOMapper.selectByUserIdAndCommentId(userId, commentId) == null ? 0L : 1L;
        }
    }

    /** 异步初始化当前用户已点赞的评论 ID，避免首次请求同步扫描历史关系。 */
    private void initCommentLikeBloom(Long userId) {
        List<Long> commentIds = commentLikeDOMapper.selectCommentIdsByUserId(userId);
        commentIds.forEach(commentId -> addCommentLikeToBloom(userId, commentId));
    }

    private void addCommentLikeToBloom(Long userId, Long commentId) {
        try {
            DefaultRedisScript<Long> script = new DefaultRedisScript<>(
                    "redis.call('BF.ADD', KEYS[1], ARGV[1]); redis.call('EXPIRE', KEYS[1], ARGV[2]); return 0",
                    Long.class);
            redisTemplate.execute(script, Collections.singletonList(
                    RedisKeyConstants.buildBloomUserCommentLikeKey(userId)), commentId, 7200);
        } catch (Exception ignored) {
            log.warn("RedisBloom 不可用，本次点赞使用数据库唯一索引保证幂等");
        }
    }

    /**
     * 查询一级评论：先查评论元数据，再批量查询 KV 正文和用户资料，避免 N+1 RPC。
     */
    @Override
    public PageResponse<FindCommentItemRspVO> findCommentPageList(FindCommentPageListReqVO reqVO) {
        long pageSize = 10L;

        Long noteId = reqVO.getNoteId();
        //生成 Redis Key
        String countKey = RedisKeyConstants.buildNoteCommentTotalKey(noteId);
        Object cachedTotal = redisTemplate.opsForHash().get(countKey, RedisKeyConstants.FIELD_COMMENT_TOTAL);

        long total = cachedTotal == null ? Optional.ofNullable(commentDOMapper.selectCommentTotalByNoteId(noteId)).orElse(0L)
                : ((Number) cachedTotal).longValue();
        if (cachedTotal == null) cacheCount(countKey, RedisKeyConstants.FIELD_COMMENT_TOTAL, total);
        long offset = PageResponse.getOffset(reqVO.getPageNo(), pageSize);
        if (total == 0) return PageResponse.success(List.of(), reqVO.getPageNo(), total, pageSize);

        //如果 ZSet 不存在
        if (!hasHotCommentList(noteId)) {
            initHotCommentList(noteId, commentDOMapper.selectPageList(noteId, 0, 500));
        }

        List<Long> cachedIds = findHotCommentIds(noteId, offset, pageSize);
        if (!cachedIds.isEmpty()) {
            Map<Long, FindCommentItemRspVO> cached = findDetails(cachedIds, true);
            List<Long> missing = cachedIds.stream().filter(id -> !cached.containsKey(id)).toList();
            if (!missing.isEmpty()) loadParentCommentVOs(commentDOMapper.selectByCommentIds(missing), noteId)
                    .forEach(vo -> cached.put(vo.getCommentId(), vo));
            List<FindCommentItemRspVO> result = cachedIds.stream().map(cached::get).filter(Objects::nonNull).toList();
            refreshLikeTotals(result);
            return PageResponse.success(result, reqVO.getPageNo(), total, pageSize);
        }
        List<CommentDO> parents = commentDOMapper.selectPageList(noteId, offset, pageSize);
        List<FindCommentItemRspVO> result = loadParentCommentVOs(parents, noteId);
        return PageResponse.success(result, reqVO.getPageNo(), total, pageSize);
    }

    //利用冗余字段批量查首条回复
    private List<FindCommentItemRspVO> loadParentCommentVOs(List<CommentDO> parents, Long noteId) {
        if (parents == null || parents.isEmpty()) return List.of();
        List<Long> children = parents.stream().map(CommentDO::getFirstReplyCommentId)
                .filter(Objects::nonNull)
                .filter(commentId -> commentId != 0L)
                .toList();
        List<CommentDO> all = new ArrayList<>(parents);
        if (!children.isEmpty()) {
            List<CommentDO> childRows = commentDOMapper.selectTwoLevelCommentByIds(children);
            if (childRows != null) all.addAll(childRows);
        }

        Map<String, String> contents = findContents(noteId, all);
        Map<Long, FindUserByIdRspDTO> users = userRpcService.findByIds(all.stream().map(CommentDO::getUserId)
                .filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(FindUserByIdRspDTO::getId, Function.identity(), (a, b) -> a));

        Map<Long, CommentDO> childMap = all.stream().filter(c -> !parents.contains(c))
                .collect(Collectors.toMap(CommentDO::getId, Function.identity(), (a, b) -> a));
        List<FindCommentItemRspVO> result = parents.stream().map(parent -> toVO(parent, contents, users, childMap.get(parent.getFirstReplyCommentId()))).toList();
        cacheCommentCounts(all);
        putDetails(result, true);
        return result;
    }

    private List<FindCommentItemRspVO> loadCommentVOs(List<CommentDO> rows, boolean useLocalCache) {
        if (rows == null || rows.isEmpty()) return List.of();
        Map<String, String> contents = findContents(rows.get(0).getNoteId(), rows);
        Map<Long, FindUserByIdRspDTO> users = userRpcService.findByIds(rows.stream().map(CommentDO::getUserId)
                .filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(FindUserByIdRspDTO::getId, Function.identity(), (a, b) -> a));
        List<FindCommentItemRspVO> result = rows.stream().map(row -> toVO(row, contents, users, null)).toList();
        cacheCommentCounts(rows);
        putDetails(result, useLocalCache);
        return result;
    }

    //读取最新计数
    private void refreshLikeTotals(List<FindCommentItemRspVO> values) {
        for (FindCommentItemRspVO value : values) {
            String key = RedisKeyConstants.buildCommentCountKey(value.getCommentId());
            Object likeTotal = redisTemplate.opsForHash().get(key, RedisKeyConstants.FIELD_LIKE_TOTAL);
            if (likeTotal != null) value.setLikeTotal(((Number) likeTotal).longValue());
            Object childTotal = redisTemplate.opsForHash().get(key, RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL);
            if (childTotal != null) value.setChildCommentTotal(((Number) childTotal).longValue());
            if (value.getFirstReplyComment() != null) refreshLikeTotals(List.of(value.getFirstReplyComment()));
        }
    }

    private void cacheCommentCounts(List<CommentDO> rows) {
        for (CommentDO row : rows) {
            String key = RedisKeyConstants.buildCommentCountKey(row.getId());
            redisTemplate.opsForHash().put(key, RedisKeyConstants.FIELD_LIKE_TOTAL,
                    Optional.ofNullable(row.getLikeTotal()).orElse(0L));
            if (row.getLevel() != null && row.getLevel() == 1) {
                redisTemplate.opsForHash().put(key, RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL,
                        Optional.ofNullable(row.getChildCommentTotal()).orElse(0L));
            }
            redisTemplate.expire(key, 3600L + ThreadLocalRandom.current().nextLong(4 * 3600L), TimeUnit.SECONDS);
        }
    }

    private void cacheCount(String key, String field, long value) {
        redisTemplate.opsForHash().put(key, field, value);
        redisTemplate.expire(key, 3600L + ThreadLocalRandom.current().nextLong(4 * 3600L), TimeUnit.SECONDS);
    }

    //一次 Feign 批量查询全部正文
    private Map<String, String> findContents(Long noteId, List<CommentDO> rows) {
        List<FindCommentContentReqDTO> keys = rows.stream().filter(c -> !Boolean.TRUE.equals(c.getIsContentEmpty()))
                .filter(c -> StringUtils.isNotBlank(c.getContentUuid()) && c.getCreateTime() != null)
                .map(c -> FindCommentContentReqDTO.builder().contentId(c.getContentUuid())
                        .yearMonth(DateConstants.DATE_FORMAT_Y_M.format(c.getCreateTime().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime())).build())
                .toList();
        return keyValueRpcService.batchFindCommentContent(noteId, keys).stream()
                .collect(Collectors.toMap(FindCommentContentRspDTO::getContentId, FindCommentContentRspDTO::getContent, (a, b) -> a));
    }

    private FindCommentItemRspVO toVO(CommentDO row, Map<String, String> contents,
                                      Map<Long, FindUserByIdRspDTO> users, CommentDO child) {
        FindUserByIdRspDTO user = users.get(row.getUserId());
        FindCommentItemRspVO.FindCommentItemRspVOBuilder builder = FindCommentItemRspVO.builder()
                .commentId(row.getId()).userId(row.getUserId()).avatar(user == null ? null : user.getAvatar())
                .nickname(user == null ? null : user.getNickName()).content(contents.get(row.getContentUuid()))
                .imageUrl(row.getImageUrl()).likeTotal(Optional.ofNullable(row.getLikeTotal()).orElse(0L))
                .childCommentTotal(Optional.ofNullable(row.getChildCommentTotal()).orElse(0L))
                .heat(row.getHeat())
                .createTime(row.getCreateTime() == null ? null : DateUtils.formatRelativeTime(row.getCreateTime().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()));
        if (child != null) builder.firstReplyComment(toVO(child, contents, users, null));
        return builder.build();
    }

    /** 从热点评论 ZSet 按热度倒序分页。 */
    private List<Long> findHotCommentIds(Long noteId, long offset, long pageSize) {
        Set<Object> values = redisTemplate.opsForZSet().reverseRange(
                RedisKeyConstants.buildCommentListKey(noteId), offset, offset + pageSize - 1);
        return toLongList(values);
    }

    /** 从二级评论 ZSet 按发布时间正序分页。 */
    private List<Long> findChildCommentIds(Long parentId, long offset, long pageSize) {
        Set<Object> values = redisTemplate.opsForZSet().range(
                RedisKeyConstants.buildChildCommentListKey(parentId), offset, offset + pageSize - 1);
        return toLongList(values);
    }

    private boolean hasHotCommentList(Long noteId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.buildCommentListKey(noteId)));
    }

    private boolean hasChildCommentList(Long parentId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstants.buildChildCommentListKey(parentId)));
    }

    /** 数据库回源后同步前 500 条热点评论到 Redis。 */
    private void initHotCommentList(Long noteId, List<CommentDO> rows) {
        String key = RedisKeyConstants.buildCommentListKey(noteId);
        redisTemplate.delete(key);
        rows.stream().limit(500).forEach(row -> redisTemplate.opsForZSet()
                .add(key, row.getId(), row.getHeat() == null ? 0D : row.getHeat().doubleValue()));
        redisTemplate.expire(key, randomExpireSeconds(), TimeUnit.SECONDS);
    }

    /** 数据库回源后同步前 60 条二级评论到 Redis。 */
    private void initChildCommentList(Long parentId, List<CommentDO> rows) {
        String key = RedisKeyConstants.buildChildCommentListKey(parentId);
        redisTemplate.delete(key);
        rows.stream().limit(60).forEach(row -> redisTemplate.opsForZSet()
                .add(key, row.getId(), row.getCreateTime() == null ? row.getId() : row.getCreateTime().getTime()));
        redisTemplate.expire(key, randomExpireSeconds(), TimeUnit.SECONDS);
    }

    /** 按 Caffeine → Redis 的顺序批量读取评论详情。 */
    private Map<Long, FindCommentItemRspVO> findDetails(List<Long> ids, boolean useLocalCache) {
        Map<Long, FindCommentItemRspVO> result = new LinkedHashMap<>();
        List<Long> redisIds = new ArrayList<>();
        for (Long id : ids) {
            String json = useLocalCache ? LOCAL_CACHE.getIfPresent(id) : null;
            if (json == null) {
                redisIds.add(id);
            } else {
                result.put(id, JsonUtils.parseObject(json, FindCommentItemRspVO.class));
            }
        }
        if (!redisIds.isEmpty()) {
            List<String> keys = redisIds.stream().map(RedisKeyConstants::buildCommentDetailKey).toList();
            List<Object> values = redisTemplate.opsForValue().multiGet(keys);
            if (values != null) {
                for (int i = 0; i < values.size(); i++) {
                    Object value = values.get(i);
                    if (value == null) continue;
                    Long id = redisIds.get(i);
                    String json = value.toString();
                    result.put(id, JsonUtils.parseObject(json, FindCommentItemRspVO.class));
                    if (useLocalCache) LOCAL_CACHE.put(id, json);
                }
            }
        }
        return result;
    }

    /** 将数据库/RPC 组装出的评论详情同步到 Redis，并按需写入 Caffeine。 */
    private void putDetails(Collection<FindCommentItemRspVO> values, boolean useLocalCache) {
        for (FindCommentItemRspVO value : values) {
            String json = JsonUtils.toJsonString(value);
            redisTemplate.opsForValue().set(RedisKeyConstants.buildCommentDetailKey(value.getCommentId()),
                    json, randomExpireSeconds(), TimeUnit.SECONDS);
            if (useLocalCache) LOCAL_CACHE.put(value.getCommentId(), json);
        }
    }

    private List<Long> toLongList(Set<Object> values) {
        if (values == null) return List.of();
        return values.stream().map(value -> Long.valueOf(value.toString())).toList();
    }

    private long randomExpireSeconds() {
        return 3600L + ThreadLocalRandom.current().nextLong(4 * 3600L);
    }

    @Override
    public void deleteCommentLocalCache(Long commentId) {
        LOCAL_CACHE.invalidate(commentId);
    }
}
