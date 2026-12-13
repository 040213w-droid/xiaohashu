package com.quanxiaoha.xiaohashu.note.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.RandomUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.common.base.Preconditions;
import com.quanxiaoha.framework.common.exception.BizException;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.common.util.DateUtils;
import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.framework.common.util.NumberUtils;
import com.quanxiaoha.framework.context.LoginUserContextHolder;
import com.quanxiaoha.xiaohashu.note.biz.constant.MQConstants;
import com.quanxiaoha.xiaohashu.note.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteCollectionDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteLikeDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteLikeDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.TopicDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.enums.*;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.CollectUnCollectNoteMqDTO;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.LikeUnlikeNoteMqDTO;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.NoteOperateMqDTO;
import com.quanxiaoha.xiaohashu.note.biz.model.dto.PublishNoteDTO;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.*;
import com.quanxiaoha.xiaohashu.note.biz.rpc.DistributedIdGeneratorRpcService;
import com.quanxiaoha.xiaohashu.note.biz.rpc.KeyValueRpcService;
import com.quanxiaoha.xiaohashu.note.biz.rpc.UserRpcService;
import com.quanxiaoha.xiaohashu.note.biz.rpc.CountRpcService;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import com.quanxiaoha.xiaohashu.note.biz.service.NoteService;
import com.quanxiaoha.xiaohashu.user.dto.resp.FindUserByIdRspDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.Map;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @author: 犬小哈
 * @date: 2024/4/7 15:41
 * @version: v1.0.0
 * @description: 笔记业务
 **/
@Service
@Slf4j
public class NoteServiceImpl implements NoteService {

    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private TopicDOMapper topicDOMapper;
    @Resource
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;
    @Resource
    private KeyValueRpcService keyValueRpcService;
    @Resource
    private UserRpcService userRpcService;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private NoteLikeDOMapper noteLikeDOMapper;
    @Resource
    private NoteCollectionDOMapper noteCollectionDOMapper;
    @Resource
    private CountRpcService countRpcService;


    /**
     * 笔记详情本地缓存
     */
    private static final Cache<Long, String> LOCAL_CACHE = Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(1, TimeUnit.HOURS) // 设置缓存条目在写入后 1 小时过期
            .build();


    /**
     * 笔记发布
     *
     * @param publishNoteReqVO
     * @return
     */
    @Override
    public Response<?> publishNote(PublishNoteReqVO publishNoteReqVO) {
        // 笔记类型
        Integer type = publishNoteReqVO.getType();

        // 获取对应类型的枚举
        NoteTypeEnum noteTypeEnum = NoteTypeEnum.valueOf(type);

        // 若非图文、视频，抛出业务业务异常
        if (Objects.isNull(noteTypeEnum)) {
            throw new BizException(ResponseCodeEnum.NOTE_TYPE_ERROR);
        }

        String imgUris = null;
        // 笔记内容是否为空，默认值为 true，即空
        Boolean isContentEmpty = true;
        String videoUri = null;
        switch (noteTypeEnum) {
            case IMAGE_TEXT: // 图文笔记
                List<String> imgUriList = publishNoteReqVO.getImgUris();
                // 校验图片是否为空
                Preconditions.checkArgument(CollUtil.isNotEmpty(imgUriList), "笔记图片不能为空");
                // 校验图片数量
                Preconditions.checkArgument(imgUriList.size() <= 8, "笔记图片不能多于 8 张");
                // 将图片链接拼接，以逗号分隔
                imgUris = StringUtils.join(imgUriList, ",");

                break;
            case VIDEO: // 视频笔记
                videoUri = publishNoteReqVO.getVideoUri();
                // 校验视频链接是否为空
                Preconditions.checkArgument(StringUtils.isNotBlank(videoUri), "笔记视频不能为空");
                break;
            default:
                break;
        }

        // RPC: 调用分布式 ID 生成服务，生成笔记 ID
        String snowflakeIdId = distributedIdGeneratorRpcService.getSnowflakeId();
        // 笔记内容 UUID
        String contentUuid = null;

        // 笔记内容
        String content = publishNoteReqVO.getContent();

        // 若用户填写了笔记内容
        if (StringUtils.isNotBlank(content)) {
            // 内容是否为空，置为 false，即不为空
            isContentEmpty = false;
            // 生成笔记内容 UUID
            contentUuid = UUID.randomUUID().toString();
            // 正文不在这里直接写 Cassandra，而是在 MySQL 本地事务提交后由事务消息消费者写入。
        }

        // 话题
        Long topicId = publishNoteReqVO.getTopicId();
        String topicName = null;
        if (Objects.nonNull(topicId)) {
            // 获取话题名称
            topicName = topicDOMapper.selectNameByPrimaryKey(topicId);
        }

        // 发布者用户 ID
        Long creatorId = LoginUserContextHolder.getUserId();
        // 写库前先删第一页缓存，发布成功后再用延迟消息二次删除。
        redisTemplate.delete(RedisKeyConstants.buildPublishedNoteListKey(creatorId));

        // 构建笔记 DO 对象
        NoteDO noteDO = NoteDO.builder()
                .id(Long.valueOf(snowflakeIdId))
                .isContentEmpty(isContentEmpty)
                .creatorId(creatorId)
                .imgUris(imgUris)
                .title(publishNoteReqVO.getTitle())
                .topicId(publishNoteReqVO.getTopicId())
                .topicName(topicName)
                .type(type)
                .visible(NoteVisibleEnum.PUBLIC.getCode())
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .status(NoteStatusEnum.NORMAL.getCode())
                .isTop(Boolean.FALSE)
                .videoUri(videoUri)
                .contentUuid(contentUuid)
                .build();

        if (StringUtils.isBlank(content)) {
            // 空正文只涉及 MySQL，无需使用分布式事务消息。
            noteDOMapper.insert(noteDO);
            sendNoteOperateMq(creatorId, noteDO.getId(), NoteOperateEnum.PUBLISH);
            sendDelayDeletePublishedListCache(creatorId);
        } else {
            PublishNoteDTO publishNoteDTO = buildPublishNoteDTO(noteDO, content);
            //然后序列化成 JSON 消息：
            Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(publishNoteDTO)).build();
           // 发送事务消息：
            TransactionSendResult sendResult = rocketMQTemplate.sendMessageInTransaction(
                    MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION, message, null);
            log.info("==> 发布笔记事务消息状态: {}", sendResult.getLocalTransactionState());
            // 本地事务回滚时不能向客户端返回发布成功。
            if (sendResult.getLocalTransactionState() == LocalTransactionState.ROLLBACK_MESSAGE) {
                throw new BizException(ResponseCodeEnum.NOTE_PUBLISH_FAIL);
            }
        }

        return Response.success();
    }


    /**
     * 笔记详情
     *
     * @param findNoteDetailReqVO
     * @return
     */
    @Override
    public Response<FindNoteDetailRspVO> findNoteDetail(FindNoteDetailReqVO findNoteDetailReqVO) {
        // 查询的笔记 ID
        Long noteId = findNoteDetailReqVO.getId();

        // 当前登录用户
        Long userId = LoginUserContextHolder.getUserId();

        // 先从本地缓存中查询
        String findNoteDetailRspVOStrLocalCache = LOCAL_CACHE.getIfPresent(noteId);
        if (StringUtils.isNotBlank(findNoteDetailRspVOStrLocalCache)) {
            FindNoteDetailRspVO findNoteDetailRspVO = JsonUtils.parseObject(findNoteDetailRspVOStrLocalCache, FindNoteDetailRspVO.class);
            log.info("==> 命中了本地缓存；{}", findNoteDetailRspVOStrLocalCache);
            // 可见性校验
            checkNoteVisibleFromVO(userId, findNoteDetailRspVO);
            return Response.success(findNoteDetailRspVO);
        }

        // 从 Redis 缓存中获取
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        String noteDetailJson = redisTemplate.opsForValue().get(noteDetailRedisKey);

        // 若缓存中有该笔记的数据，则直接返回
        if (StringUtils.isNotBlank(noteDetailJson)) {
            FindNoteDetailRspVO findNoteDetailRspVO = JsonUtils.parseObject(noteDetailJson, FindNoteDetailRspVO.class);
            // 异步线程中将用户信息存入本地缓存
            threadPoolTaskExecutor.submit(() -> {
                // 写入本地缓存
                LOCAL_CACHE.put(noteId,
                        Objects.isNull(findNoteDetailRspVO) ? "null" : JsonUtils.toJsonString(findNoteDetailRspVO));
            });
            // 可见性校验
            checkNoteVisibleFromVO(userId, findNoteDetailRspVO);

            return Response.success(findNoteDetailRspVO);
        }

        // 查询笔记
        NoteDO noteDO = noteDOMapper.selectByPrimaryKey(noteId);

        // 若该笔记不存在，则抛出业务异常
        if (Objects.isNull(noteDO)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 可见性校验
        Integer visible = noteDO.getVisible();
        checkNoteVisible(visible, userId, noteDO.getCreatorId());

        // RPC: 调用用户服务
        Long creatorId = noteDO.getCreatorId();
        FindUserByIdRspDTO findUserByIdRspDTO = userRpcService.findById(creatorId);

        // 历史笔记的作者账号可能已经注销。笔记内容仍允许查看，此时返回友好占位信息，
        // 不能因为用户服务查不到作者就让整个详情接口空指针失败。
        String creatorName = Objects.isNull(findUserByIdRspDTO)
                ? "已注销用户" : findUserByIdRspDTO.getNickName();
        String creatorAvatar = Objects.isNull(findUserByIdRspDTO)
                ? null : findUserByIdRspDTO.getAvatar();

        // RPC: 调用 K-V 存储服务获取内容
        String content = null;
        if (Objects.equals(noteDO.getIsContentEmpty(), Boolean.FALSE)) {
            content = keyValueRpcService.findNoteContent(noteDO.getContentUuid());
        }

        // 笔记类型
        Integer noteType = noteDO.getType();
        // 图文笔记图片链接(字符串)
        String imgUrisStr = noteDO.getImgUris();
        // 图文笔记图片链接(集合)
        List<String> imgUris = null;
        // 如果查询的是图文笔记，需要将图片链接的逗号分隔开，转换成集合
        if (Objects.equals(noteType, NoteTypeEnum.IMAGE_TEXT.getCode())
                && StringUtils.isNotBlank(imgUrisStr)) {
            imgUris = List.of(imgUrisStr.split(","));
        }

        // 构建返参 VO 实体类
        FindNoteDetailRspVO findNoteDetailRspVO = FindNoteDetailRspVO.builder()
                .id(noteDO.getId())
                .type(noteDO.getType())
                .title(noteDO.getTitle())
                .content(content)
                .imgUris(imgUris)
                .topicId(noteDO.getTopicId())
                .topicName(noteDO.getTopicName())
                .creatorId(noteDO.getCreatorId())
                .creatorName(creatorName)
                .avatar(creatorAvatar)
                .videoUri(noteDO.getVideoUri())
                .updateTime(noteDO.getUpdateTime())
                .visible(noteDO.getVisible())
                .build();



        // 异步线程中将笔记详情存入 Redis
        threadPoolTaskExecutor.submit(() -> {
            String noteDetailJson1 = JsonUtils.toJsonString(findNoteDetailRspVO);
            // 过期时间（保底1天 + 随机秒数，将缓存过期时间打散，防止同一时间大量缓存失效，导致数据库压力太大）
            long expireSeconds = 60*60*24 + RandomUtil.randomInt(60*60*24);
            redisTemplate.opsForValue().set(noteDetailRedisKey, noteDetailJson1, expireSeconds, TimeUnit.SECONDS);
        });

        return Response.success(findNoteDetailRspVO);
    }

    /**
     * 校验笔记的可见性（针对 VO 实体类）
     * @param userId
     * @param findNoteDetailRspVO
     */
    private void checkNoteVisibleFromVO(Long userId, FindNoteDetailRspVO findNoteDetailRspVO) {
        if (Objects.nonNull(findNoteDetailRspVO)) {
            Integer visible = findNoteDetailRspVO.getVisible();
            checkNoteVisible(visible, userId, findNoteDetailRspVO.getCreatorId());
        }
    }

    /**
     * 校验笔记的可见性
     * @param visible 是否可见
     * @param currUserId 当前用户 ID
     * @param creatorId 笔记创建者
     */
    private void checkNoteVisible(Integer visible, Long currUserId, Long creatorId) {
        if (Objects.equals(visible, NoteVisibleEnum.PRIVATE.getCode())
                && !Objects.equals(currUserId, creatorId)) {
            throw new BizException(ResponseCodeEnum.NOTE_PRIVATE);
        }
    }


    /**
     * 笔记更新
     *
     * @param updateNoteReqVO
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Response<?> updateNote(UpdateNoteReqVO updateNoteReqVO) {
        // 笔记 ID
        Long noteId = updateNoteReqVO.getId();
        // 笔记类型
        Integer type = updateNoteReqVO.getType();

        // 获取对应类型的枚举
        NoteTypeEnum noteTypeEnum = NoteTypeEnum.valueOf(type);

        // 若非图文、视频，抛出业务业务异常
        if (Objects.isNull(noteTypeEnum)) {
            throw new BizException(ResponseCodeEnum.NOTE_TYPE_ERROR);
        }

        String imgUris = null;
        String videoUri = null;
        switch (noteTypeEnum) {
            case IMAGE_TEXT: // 图文笔记
                List<String> imgUriList = updateNoteReqVO.getImgUris();
                // 校验图片是否为空
                Preconditions.checkArgument(CollUtil.isNotEmpty(imgUriList), "笔记图片不能为空");
                // 校验图片数量
                Preconditions.checkArgument(imgUriList.size() <= 8, "笔记图片不能多于 8 张");

                imgUris = StringUtils.join(imgUriList, ",");
                break;
            case VIDEO: // 视频笔记
                videoUri = updateNoteReqVO.getVideoUri();
                // 校验视频链接是否为空
                Preconditions.checkArgument(StringUtils.isNotBlank(videoUri), "笔记视频不能为空");
                break;
            default:
                break;
        }

        // 当前登录用户 ID
        Long currUserId = LoginUserContextHolder.getUserId();
        NoteDO selectNoteDO = noteDOMapper.selectByPrimaryKey(noteId);

        // 笔记不存在
        if (Objects.isNull(selectNoteDO)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 判断权限：非笔记发布者不允许更新笔记
        if (!Objects.equals(currUserId, selectNoteDO.getCreatorId())) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }


        // 话题
        Long topicId = updateNoteReqVO.getTopicId();
        String topicName = null;
        if (Objects.nonNull(topicId)) {
            topicName = topicDOMapper.selectNameByPrimaryKey(topicId);

            // 判断一下提交的话题, 是否是真实存在的
            if (StringUtils.isBlank(topicName)) throw new BizException(ResponseCodeEnum.NOTE_TYPE_ERROR);
        }


        // 删除 Redis 缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        redisTemplate.delete(noteDetailRedisKey);
        // 删除该作者的发布列表缓存
        redisTemplate.delete(RedisKeyConstants.buildPublishedNoteListKey(currUserId));

        // 更新笔记元数据表 t_note
        String content = updateNoteReqVO.getContent();
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .isContentEmpty(StringUtils.isBlank(content))
                .imgUris(imgUris)
                .title(updateNoteReqVO.getTitle())
                .topicId(updateNoteReqVO.getTopicId())
                .topicName(topicName)
                .type(type)
                .updateTime(LocalDateTime.now())
                .videoUri(videoUri)
                .build();

        noteDOMapper.updateByPrimaryKey(noteDO);

        // 一致性保证：延迟双删策略

        // 异步发送延时消息    把笔记ID放进消息，消费者据此找到要删除的笔记详情缓存
        Message<String> message = MessageBuilder
                .withPayload(String.valueOf(noteId))
                .build();

        //异步把消息发往“延迟删除笔记 Redis 缓存”的 Topic
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELAY_DELETE_NOTE_REDIS_CACHE, message,
                new SendCallback() {
                    @Override
                    public void onSuccess(SendResult sendResult) {
                        log.info("## 延时删除 Redis 笔记缓存消息发送成功...");
                    }

                    @Override
                    public void onException(Throwable e) {
                        log.error("## 延时删除 Redis 笔记缓存消息发送失败...", e);
                    }
                },
                3000, // 超时时间(毫秒)
                1 // 延迟级别，1 表示延时 1s
        );

        sendDelayDeletePublishedListCache(currUserId);


        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");


        // 笔记内容更新
        // 查询此篇笔记内容对应的 UUID
        NoteDO noteDO1 = noteDOMapper.selectByPrimaryKey(noteId);
        String contentUuid = noteDO1.getContentUuid();

        // 笔记内容是否更新成功
        boolean isUpdateContentSuccess = false;
        if (StringUtils.isBlank(content)) {
            // 若笔记内容为空，则删除 K-V 存储
            isUpdateContentSuccess = keyValueRpcService.deleteNoteContent(contentUuid);
        } else {
            // 若将无内容的笔记，更新为了有内容的笔记，需要重新生成 UUID
            contentUuid = StringUtils.isBlank(contentUuid) ? UUID.randomUUID().toString() : contentUuid;
            // 调用 K-V 更新短文本
            isUpdateContentSuccess = keyValueRpcService.saveNoteContent(contentUuid, content);
        }

        // 如果更新失败，抛出业务异常，回滚事务
        if (!isUpdateContentSuccess) {
            throw new BizException(ResponseCodeEnum.NOTE_UPDATE_FAIL);
        }

        return Response.success();
    }


    /**
     * 删除本地笔记缓存
     *
     * @param noteId
     */
    @Override
    public void deleteNoteLocalCache(Long noteId) {
        LOCAL_CACHE.invalidate(noteId);
    }


    /**
     * 删除笔记
     *
     * @param deleteNoteReqVO
     * @return
     */
    @Override
    public Response<?> deleteNote(DeleteNoteReqVO deleteNoteReqVO) {
        // 笔记 ID
        Long noteId = deleteNoteReqVO.getId();

        NoteDO selectNoteDO = noteDOMapper.selectByPrimaryKey(noteId);

        // 判断笔记是否存在
        if (Objects.isNull(selectNoteDO)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 判断权限：非笔记发布者不允许删除笔记
        Long currUserId = LoginUserContextHolder.getUserId();
        if (!Objects.equals(currUserId, selectNoteDO.getCreatorId())) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }


        // 逻辑删除
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .status(NoteStatusEnum.DELETED.getCode())
                .updateTime(LocalDateTime.now())
                .build();

        int count = noteDOMapper.updateByPrimaryKeySelective(noteDO);

        // 若影响的行数为 0，则表示该笔记不存在
        if (count == 0) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 删除缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);

        //删除以 noteId 为键的这篇笔记的详情缓存
        redisTemplate.delete(noteDetailRedisKey);
        //删除以当前用户 ID 为键的已发布笔记列表缓存
        redisTemplate.delete(RedisKeyConstants.buildPublishedNoteListKey(currUserId));

        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        // 逻辑删除成功后通知计数服务，用户发布笔记数 -1。
        sendNoteOperateMq(selectNoteDO.getCreatorId(), noteId, NoteOperateEnum.DELETE);
        sendDelayDeletePublishedListCache(currUserId);

        return Response.success();
    }

    /** 将数据库实体和正文合并成事务消息 DTO。 */
    private PublishNoteDTO buildPublishNoteDTO(NoteDO noteDO, String content) {
        return PublishNoteDTO.builder().id(noteDO.getId()).title(noteDO.getTitle())
                .isContentEmpty(noteDO.getIsContentEmpty()).creatorId(noteDO.getCreatorId())
                .topicId(noteDO.getTopicId()).topicName(noteDO.getTopicName()).isTop(noteDO.getIsTop())
                .type(noteDO.getType()).imgUris(noteDO.getImgUris()).videoUri(noteDO.getVideoUri())
                .visible(noteDO.getVisible()).createTime(noteDO.getCreateTime()).updateTime(noteDO.getUpdateTime())
                .status(noteDO.getStatus()).contentUuid(noteDO.getContentUuid()).content(content).build();
    }

    /**
     * 发送笔记发布、删除计数消息。
     */
    private void sendNoteOperateMq(Long creatorId, Long noteId, NoteOperateEnum operationType) {
        NoteOperateMqDTO mqDTO = NoteOperateMqDTO.builder()
                .creatorId(creatorId)
                .noteId(noteId)
                .type(operationType.getCode())
                .build();
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(mqDTO)).build();
        String tag = Objects.equals(operationType, NoteOperateEnum.PUBLISH)
                ? MQConstants.TAG_NOTE_PUBLISH : MQConstants.TAG_NOTE_DELETE;
        String destination = MQConstants.TOPIC_NOTE_OPERATE + ":" + tag;

        rocketMQTemplate.asyncSend(destination, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记发布数】MQ 发送成功，operation: {}, SendResult: {}",
                        operationType, sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记发布数】MQ 发送异常，operation: {}", operationType, throwable);
            }
        });
    }


    /**
     * 笔记仅对自己可见
     *
     * @param updateNoteVisibleOnlyMeReqVO
     * @return
     */
    @Override
    public Response<?> visibleOnlyMe(UpdateNoteVisibleOnlyMeReqVO updateNoteVisibleOnlyMeReqVO) {
        // 笔记 ID
        Long noteId = updateNoteVisibleOnlyMeReqVO.getId();

        NoteDO selectNoteDO = noteDOMapper.selectByPrimaryKey(noteId);

        // 判断笔记是否存在
        if (Objects.isNull(selectNoteDO)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        // 判断权限：非笔记发布者不允许修改笔记权限
        Long currUserId = LoginUserContextHolder.getUserId();
        if (!Objects.equals(currUserId, selectNoteDO.getCreatorId())) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }

        // 构建更新 DO 实体类
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .visible(NoteVisibleEnum.PRIVATE.getCode()) // 可见性设置为仅对自己可见
                .updateTime(LocalDateTime.now())
                .build();

        // 执行更新 SQL
        int count = noteDOMapper.updateVisibleOnlyMe(noteDO);

        // 若影响的行数为 0，则表示该笔记无法修改为仅自己可见
        if (count == 0) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_VISIBLE_ONLY_ME);
        }

        // 删除 Redis 缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        redisTemplate.delete(noteDetailRedisKey);

        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        return Response.success();
    }

    /**
     * 笔记置顶 / 取消置顶
     *
     * @param topNoteReqVO
     * @return
     */
    @Override
    public Response<?> topNote(TopNoteReqVO topNoteReqVO) {
        // 笔记 ID
        Long noteId = topNoteReqVO.getId();
        // 是否置顶
        Boolean isTop = topNoteReqVO.getIsTop();

        // 当前登录用户 ID
        Long currUserId = LoginUserContextHolder.getUserId();

        // 构建置顶/取消置顶 DO 实体类
        NoteDO noteDO = NoteDO.builder()
                .id(noteId)
                .isTop(isTop)
                .updateTime(LocalDateTime.now())
                .creatorId(currUserId) // 只有笔记所有者，才能置顶/取消置顶笔记
                .build();

        int count = noteDOMapper.updateIsTop(noteDO);

        if (count == 0) {
            throw new BizException(ResponseCodeEnum.NOTE_CANT_OPERATE);
        }

        // 删除 Redis 缓存
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        redisTemplate.delete(noteDetailRedisKey);

        // 同步发送广播模式 MQ，将所有实例中的本地缓存都删除掉
        rocketMQTemplate.syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
        log.info("====> MQ：删除笔记本地缓存发送成功...");

        return Response.success();
    }


    /**
     * 点赞笔记
     *
     * @param likeNoteReqVO
     * @return
     */
    @Override
    public Response<?> likeNote(LikeNoteReqVO likeNoteReqVO) {
        // 笔记 ID
        long noteId = likeNoteReqVO.getId();

        // 1. 校验被点赞的笔记是否存在
        checkNoteIsExist(noteId);

        // 2. 判断目标笔记，是否已经点赞过
        // 当前登录用户ID
        Long userId = LoginUserContextHolder.getUserId();

        // 布隆过滤器 Key
        String bloomUserNoteLikeListKey = RedisKeyConstants.buildBloomUserNoteLikeListKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/bloom_note_like_check.lua")));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(bloomUserNoteLikeListKey), noteId);

        NoteLikeLuaResultEnum noteLikeLuaResultEnum = NoteLikeLuaResultEnum.valueOf(result);

        if (Objects.isNull(noteLikeLuaResultEnum)) {
            log.error("==> 点赞校验 Lua 脚本返回未知结果: {}", result);
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }

        switch (noteLikeLuaResultEnum) {
            // Redis 中布隆过滤器不存在
            case BLOOM_NOT_EXIST -> {
                // Bloom 不存在时不能只校验当前笔记，还要恢复用户点赞过的其他笔记。
                int count = noteLikeDOMapper.selectCountByUserIdAndNoteId(userId, noteId);
                long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);
                List<Long> likedNoteIds = noteLikeDOMapper.selectNoteIdsByUserId(userId);

                // 先恢复完整 Bloom，避免当前请求之后丢失对其他已点赞笔记的判断。
                if (count == 0) {
                    likedNoteIds.add(noteId);
                }
                batchAddNoteIds2BloomAndExpire(likedNoteIds, expireSeconds,
                        bloomUserNoteLikeListKey, "lua/bloom_batch_add_note_like_and_expire.lua");

                // 数据库是最终判断依据，当前笔记已经点赞则拒绝重复操作。
                if (count > 0) {
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_LIKED);
                }
            }
            // 目标笔记已经被点赞
            case NOTE_NOT_LIKED -> {
                // Lua 脚本已将当前笔记 ID 添加到 Bloom 过滤器
            }
            case NOTE_LIKED -> {
                // Bloom 命中可能是误判，必须以数据库中的有效点赞记录为最终依据。
                int count = noteLikeDOMapper.selectCountByUserIdAndNoteId(userId, noteId);
                if (count > 0) {
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_LIKED);
                }
            }
        }

        // 3. 更新用户 ZSET 点赞列表
        LocalDateTime now = LocalDateTime.now();
        long timestamp = DateUtils.localDateTime2Timestamp(now);
        String userNoteLikeListKey = RedisKeyConstants.buildUserNoteLikeListKey(userId);

        DefaultRedisScript<Long> zsetScript = new DefaultRedisScript<>();
        zsetScript.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/note_like_zset_check_and_add.lua")));
        zsetScript.setResultType(Long.class);

        Long zsetResult = redisTemplate.execute(zsetScript,
                Collections.singletonList(userNoteLikeListKey), noteId, timestamp);

        if (Objects.isNull(zsetResult)) {
            log.error("==> 更新用户点赞 ZSET 时 Lua 返回空, userId: {}, noteId: {}", userId, noteId);
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }

        if (Objects.equals(zsetResult, NoteLikeLuaResultEnum.ZSET_NOT_EXIST.getCode())) {
            initUserNoteLikeZSet(userId, noteId, timestamp, userNoteLikeListKey);
        } else if (!Objects.equals(zsetResult, 0L)) {
            log.error("==> 更新用户点赞 ZSET 时 Lua 返回未知结果: {}", zsetResult);
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }

        // 4. 发送顺序 MQ，将点赞数据异步落库
        LikeUnlikeNoteMqDTO mqDTO = LikeUnlikeNoteMqDTO.builder()
                .userId(userId)
                .noteId(noteId)
                .type(LikeUnlikeNoteTypeEnum.LIKE.getCode())
                .createTime(now)
                .build();

        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(mqDTO)).build();
        String destination = MQConstants.TOPIC_LIKE_OR_UNLIKE + ":" + MQConstants.TAG_LIKE;

        rocketMQTemplate.asyncSendOrderly(destination, message, userId.toString(), new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 点赞 MQ 发送成功, userId: {}, noteId: {}, sendResult: {}",
                        userId, noteId, sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 点赞 MQ 发送失败, userId: {}, noteId: {}", userId, noteId, throwable);
            }
        });

        return Response.success();
    }

    /**
     * 从数据库初始化用户点赞 ZSET，并将本次点赞一并写入。
     */
    private void initUserNoteLikeZSet(Long userId, Long currentNoteId, long currentTimestamp,
                                     String userNoteLikeListKey) {
        List<NoteLikeDO> noteLikeDOS = noteLikeDOMapper.selectByUserId(userId);
        long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);

        List<Object> luaArgs = new ArrayList<>((noteLikeDOS.size() + 1) * 2 + 1);
        for (NoteLikeDO noteLikeDO : noteLikeDOS) {
            if (Objects.nonNull(noteLikeDO.getNoteId()) && Objects.nonNull(noteLikeDO.getCreateTime())) {
                luaArgs.add(DateUtils.localDateTime2Timestamp(noteLikeDO.getCreateTime()));
                luaArgs.add(noteLikeDO.getNoteId());
            }
        }

        // 数据库中的历史点赞尚不包含本次操作，需要一并写入 ZSET。
        luaArgs.add(currentTimestamp);
        luaArgs.add(currentNoteId);
        luaArgs.add(expireSeconds);

        DefaultRedisScript<Long> batchScript = new DefaultRedisScript<>();
        batchScript.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/note_like_zset_batch_add_and_expire.lua")));
        batchScript.setResultType(Long.class);
        redisTemplate.execute(batchScript, Collections.singletonList(userNoteLikeListKey), luaArgs.toArray());
    }


    /**
     * 校验笔记是否存在
     * @param noteId
     */
    private void checkNoteIsExist(Long noteId) {
        // 先从本地缓存校验
        String findNoteDetailRspVOStrLocalCache = LOCAL_CACHE.getIfPresent(noteId);
        // 解析 Json 字符串为 VO 对象
        FindNoteDetailRspVO findNoteDetailRspVO = JsonUtils.parseObject(findNoteDetailRspVOStrLocalCache, FindNoteDetailRspVO.class);

        // 若本地缓存没有
        if (Objects.isNull(findNoteDetailRspVO)) {
            // 再从 Redis 中校验
            String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);

            String noteDetailJson = redisTemplate.opsForValue().get(noteDetailRedisKey);

            // 解析 Json 字符串为 VO 对象
            findNoteDetailRspVO = JsonUtils.parseObject(noteDetailJson, FindNoteDetailRspVO.class);

            // 都不存在，再查询数据库校验是否存在
            if (Objects.isNull(findNoteDetailRspVO)) {
                int count = noteDOMapper.selectCountByNoteId(noteId);

                // 若数据库中也不存在，提示用户
                if (count == 0) {
                    throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
                }

                // 若数据库中存在，异步同步一下缓存
                threadPoolTaskExecutor.submit(() -> {
                    FindNoteDetailReqVO findNoteDetailReqVO = FindNoteDetailReqVO.builder().id(noteId).build();
                    findNoteDetail(findNoteDetailReqVO);
                });
            }
        }
    }




    /**
     * 异步初始化布隆过滤器
     * @param userId
     * @param
     * @param expireSeconds
     * @param bloomUserNoteLikeListKey
     */
    private void asynBatchAddNoteLike2BloomAndExpire(Long userId, long expireSeconds, String bloomUserNoteLikeListKey) {
        threadPoolTaskExecutor.submit(() -> {
            try {
                // 异步全量同步一下，并设置过期时间
                List<Long> likedNoteIds = noteLikeDOMapper.selectNoteIdsByUserId(userId);

                if (CollUtil.isNotEmpty(likedNoteIds)) {
                    DefaultRedisScript<Long> script = new DefaultRedisScript<>();
                    // Lua 脚本路径
                    script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/bloom_batch_add_note_like_and_expire.lua")));
                    // 返回值类型
                    script.setResultType(Long.class);

                    // 构建 Lua 参数
                    List<Object> luaArgs = new ArrayList<>(likedNoteIds.size() + 1);
                    luaArgs.addAll(likedNoteIds); // 将每个点赞的笔记 ID 传入
                    luaArgs.add(expireSeconds);  // 最后一个参数是过期时间（秒）
                    redisTemplate.execute(script, Collections.singletonList(bloomUserNoteLikeListKey), luaArgs.toArray());
                }
            } catch (Exception e) {
                log.error("## 异步初始化布隆过滤器异常: ", e);
            }
        });
    }

    /**
     * 批量写入 Bloom 过滤器并设置过期时间。
     *
     * @param noteIds       需要写入的笔记 ID
     * @param expireSeconds 过期秒数
     * @param bloomKey      Bloom Redis Key
     * @param scriptPath    对应业务的批量 Lua 脚本路径
     */
    private void batchAddNoteIds2BloomAndExpire(List<Long> noteIds, long expireSeconds,
                                                String bloomKey, String scriptPath) {
        if (CollUtil.isEmpty(noteIds)) {
            return;
        }

        DefaultRedisScript<Long> batchScript = new DefaultRedisScript<>();
        batchScript.setScriptSource(new ResourceScriptSource(new ClassPathResource(scriptPath)));
        batchScript.setResultType(Long.class);

        List<Object> luaArgs = new ArrayList<>(noteIds.size() + 1);
        luaArgs.addAll(noteIds);
        luaArgs.add(expireSeconds);
        redisTemplate.execute(batchScript, Collections.singletonList(bloomKey), luaArgs.toArray());
    }


    /**
     * 取消点赞笔记
     *
     * @param unlikeNoteReqVO
     * @return
     */
    @Override
    public Response<?> unlikeNote(UnlikeNoteReqVO unlikeNoteReqVO) {
        // 笔记ID
        Long noteId = unlikeNoteReqVO.getId();

        // 1. 校验笔记是否真实存在
        checkNoteIsExist(noteId);

        // 2. 校验笔记是否被点赞过
        // 当前登录用户ID
        Long userId = LoginUserContextHolder.getUserId();

        // 布隆过滤器 Key
        String bloomUserNoteLikeListKey = RedisKeyConstants.buildBloomUserNoteLikeListKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // Lua 脚本路径
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/bloom_note_unlike_check.lua")));
        // 返回值类型
        script.setResultType(Long.class);

        // 执行 Lua 脚本，拿到返回结果
        Long result = redisTemplate.execute(script, Collections.singletonList(bloomUserNoteLikeListKey), noteId);

        NoteUnlikeLuaResultEnum noteUnlikeLuaResultEnum = NoteUnlikeLuaResultEnum.valueOf(result);
        if (Objects.isNull(noteUnlikeLuaResultEnum)) {
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }

        // Bloom 返回 0 可以确定未点赞；返回 1 仍需数据库确认，以处理误判和取消后的旧位。
        if (Objects.equals(noteUnlikeLuaResultEnum, NoteUnlikeLuaResultEnum.NOTE_NOT_LIKED)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_LIKED);
        }

        int likedCount = noteLikeDOMapper.selectCountByUserIdAndNoteId(userId, noteId);
        if (likedCount == 0) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_LIKED);
        }

        // Bloom Key 过期后，从数据库恢复用户的完整点赞集合。
        if (Objects.equals(noteUnlikeLuaResultEnum, NoteUnlikeLuaResultEnum.NOT_EXIST)) {
            long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);
            List<Long> likedNoteIds = noteLikeDOMapper.selectNoteIdsByUserId(userId);
            batchAddNoteIds2BloomAndExpire(likedNoteIds, expireSeconds,
                    bloomUserNoteLikeListKey, "lua/bloom_batch_add_note_like_and_expire.lua");
        }

        // 3. 能走到这里，说明布隆过滤器判断已点赞，直接删除 ZSET 中已点赞的笔记 ID
        // 用户点赞列表 ZSet Key
        String userNoteLikeZSetKey = RedisKeyConstants.buildUserNoteLikeListKey(userId);

        redisTemplate.opsForZSet().remove(userNoteLikeZSetKey, noteId);

        // 4. 发送 MQ, 数据更新落库
        // 构建消息体 DTO
        LikeUnlikeNoteMqDTO likeUnlikeNoteMqDTO = LikeUnlikeNoteMqDTO.builder()
                .userId(userId)
                .noteId(noteId)
                .type(LikeUnlikeNoteTypeEnum.UNLIKE.getCode()) // 取消点赞笔记
                .createTime(LocalDateTime.now())
                .build();

        // 构建消息对象，并将 DTO 转成 Json 字符串设置到消息体中
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(likeUnlikeNoteMqDTO))
                .build();

        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_LIKE_OR_UNLIKE + ":" + MQConstants.TAG_UNLIKE;

        String hashKey = String.valueOf(userId);

        // 异步发送 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSendOrderly(destination, message, hashKey, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记取消点赞】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记取消点赞】MQ 发送异常: ", throwable);
            }
        });

        return Response.success();
    }


    /**
     * 收藏笔记
     *
     * @param collectNoteReqVO
     * @return
     */
    @Override
    public Response<?> collectNote(CollectNoteReqVO collectNoteReqVO) {
        // 笔记 ID
        Long noteId = collectNoteReqVO.getId();

        // 1. 校验被收藏的笔记是否存在
        checkNoteIsExist(noteId);

        // 2. 使用 Bloom 过滤器和数据库共同校验收藏状态
        Long userId = LoginUserContextHolder.getUserId();
        String bloomUserNoteCollectListKey = RedisKeyConstants.buildBloomUserNoteCollectListKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/bloom_note_collect_check.lua")));
        script.setResultType(Long.class);

        Long result = redisTemplate.execute(script, Collections.singletonList(bloomUserNoteCollectListKey), noteId);
        NoteCollectLuaResultEnum noteCollectLuaResultEnum = NoteCollectLuaResultEnum.valueOf(result);
        if (Objects.isNull(noteCollectLuaResultEnum)) {
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }

        switch (noteCollectLuaResultEnum) {
            case NOT_EXIST -> {
                // Bloom 不存在时，恢复全部历史收藏，不能只添加当前笔记。
                int count = noteCollectionDOMapper.selectCountByUserIdAndNoteId(userId, noteId);
                long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);
                List<Long> collectedNoteIds = noteCollectionDOMapper.selectNoteIdsByUserId(userId);
                if (count == 0) {
                    collectedNoteIds.add(noteId);
                }
                batchAddNoteIds2BloomAndExpire(collectedNoteIds, expireSeconds,
                        bloomUserNoteCollectListKey, "lua/bloom_batch_add_note_collect_and_expire.lua");

                if (count > 0) {
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_COLLECTED);
                }
            }
            case NOTE_COLLECTED -> {
                // Bloom 存在误判概率，因此命中后必须回查数据库。
                int count = noteCollectionDOMapper.selectCountByUserIdAndNoteId(userId, noteId);
                if (count > 0) {
                    throw new BizException(ResponseCodeEnum.NOTE_ALREADY_COLLECTED);
                }
            }
            case NOTE_COLLECTED_SUCCESS -> {
                // Lua 已将当前笔记写入 Bloom，继续处理 ZSET 和 MQ。
            }
        }

        // 3. 更新用户最近收藏的 300 篇笔记 ZSET
        LocalDateTime now = LocalDateTime.now();
        long timestamp = DateUtils.localDateTime2Timestamp(now);
        String userNoteCollectZSetKey = RedisKeyConstants.buildUserNoteCollectZSetKey(userId);

        DefaultRedisScript<Long> zsetScript = new DefaultRedisScript<>();
        zsetScript.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/note_collect_check_and_update_zset.lua")));
        zsetScript.setResultType(Long.class);

        Long zsetResult = redisTemplate.execute(zsetScript,
                Collections.singletonList(userNoteCollectZSetKey), noteId, timestamp);
        if (Objects.isNull(zsetResult)) {
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }
        if (Objects.equals(zsetResult, NoteCollectLuaResultEnum.NOT_EXIST.getCode())) {
            initUserNoteCollectZSet(userId, noteId, timestamp, userNoteCollectZSetKey);
        } else if (!Objects.equals(zsetResult, 0L)) {
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }

        // 4. 发送顺序 MQ，将收藏关系异步落库
        sendCollectUnCollectMq(userId, noteId, CollectUnCollectNoteTypeEnum.COLLECT, now);

        return Response.success();
    }


    /**
     * 取消收藏笔记
     *
     * @param unCollectNoteReqVO
     * @return
     */
    @Override
    public Response<?> unCollectNote(UnCollectNoteReqVO unCollectNoteReqVO) {
        // 笔记 ID
        Long noteId = unCollectNoteReqVO.getId();

        // 1. 校验笔记是否真实存在
        checkNoteIsExist(noteId);

        // 2. 校验笔记是否被收藏过
        Long userId = LoginUserContextHolder.getUserId();
        String bloomKey = RedisKeyConstants.buildBloomUserNoteCollectListKey(userId);

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/bloom_note_uncollect_check.lua")));
        script.setResultType(Long.class);
        Long result = redisTemplate.execute(script, Collections.singletonList(bloomKey), noteId);

        NoteUnCollectLuaResultEnum luaResultEnum = NoteUnCollectLuaResultEnum.valueOf(result);
        if (Objects.isNull(luaResultEnum)) {
            throw new BizException(ResponseCodeEnum.SYSTEM_ERROR);
        }
        if (Objects.equals(luaResultEnum, NoteUnCollectLuaResultEnum.NOTE_NOT_COLLECTED)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_COLLECTED);
        }

        // Bloom 命中可能是误判或取消后的旧位，最终状态以数据库为准。
        int count = noteCollectionDOMapper.selectCountByUserIdAndNoteId(userId, noteId);
        if (count == 0) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_COLLECTED);
        }

        if (Objects.equals(luaResultEnum, NoteUnCollectLuaResultEnum.NOT_EXIST)) {
            long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);
            List<Long> collectedNoteIds = noteCollectionDOMapper.selectNoteIdsByUserId(userId);
            batchAddNoteIds2BloomAndExpire(collectedNoteIds, expireSeconds, bloomKey,
                    "lua/bloom_batch_add_note_collect_and_expire.lua");
        }

        // 3. 删除 ZSET 中已收藏的笔记 ID
        String zsetKey = RedisKeyConstants.buildUserNoteCollectZSetKey(userId);
        redisTemplate.opsForZSet().remove(zsetKey, noteId);

        // 4. 发送顺序 MQ，更新数据库收藏状态
        sendCollectUnCollectMq(userId, noteId, CollectUnCollectNoteTypeEnum.UN_COLLECT,
                LocalDateTime.now());

        return Response.success();
    }

    /**
     * 初始化用户收藏 ZSET。数据库只取最近 299 条，再加入当前收藏，确保最多保留 300 条。
     */
    private void initUserNoteCollectZSet(Long userId, Long currentNoteId, long currentTimestamp,
                                        String zsetKey) {
        List<NoteCollectionDO> recentCollections = noteCollectionDOMapper.selectRecentByUserId(userId, 299);
        long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);
        List<Object> luaArgs = new ArrayList<>((recentCollections.size() + 1) * 2 + 1);

        for (NoteCollectionDO collectionDO : recentCollections) {
            if (Objects.nonNull(collectionDO.getNoteId()) && Objects.nonNull(collectionDO.getCreateTime())) {
                luaArgs.add(DateUtils.localDateTime2Timestamp(collectionDO.getCreateTime()));
                luaArgs.add(collectionDO.getNoteId());
            }
        }
        luaArgs.add(currentTimestamp);
        luaArgs.add(currentNoteId);
        luaArgs.add(expireSeconds);

        DefaultRedisScript<Long> batchScript = new DefaultRedisScript<>();
        batchScript.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("lua/batch_add_note_collect_zset_and_expire.lua")));
        batchScript.setResultType(Long.class);
        redisTemplate.execute(batchScript, Collections.singletonList(zsetKey), luaArgs.toArray());
    }

    /**
     * 按用户 ID 选择同一消息队列，保证收藏与取消收藏严格有序。
     */
    private void sendCollectUnCollectMq(Long userId, Long noteId,
                                        CollectUnCollectNoteTypeEnum operationType,
                                        LocalDateTime createTime) {
        CollectUnCollectNoteMqDTO mqDTO = CollectUnCollectNoteMqDTO.builder()
                .userId(userId)
                .noteId(noteId)
                .type(operationType.getCode())
                .createTime(createTime)
                .build();

        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(mqDTO)).build();
        String tag = Objects.equals(operationType, CollectUnCollectNoteTypeEnum.COLLECT)
                ? MQConstants.TAG_COLLECT : MQConstants.TAG_UN_COLLECT;
        String destination = MQConstants.TOPIC_COLLECT_OR_UN_COLLECT + ":" + tag;

        rocketMQTemplate.asyncSendOrderly(destination, message, userId.toString(), new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记收藏操作】MQ 发送成功，operation: {}, SendResult: {}",
                        operationType, sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记收藏操作】MQ 发送异常，operation: {}", operationType, throwable);
            }
        });
    }

    /**
     * 查询当前用户对笔记的状态。数据库作为最终事实来源，未登录时统一返回 false。
     */
    @Override
    public Response<FindNoteIsLikedAndCollectedRspVO> isLikedAndCollectedData(
            FindNoteIsLikedAndCollectedReqVO requestVO) {
        Long noteId = requestVO.getNoteId();
        Long userId = LoginUserContextHolder.getUserId();
        boolean liked = false;
        boolean collected = false;
        if (Objects.nonNull(userId)) {
            liked = noteLikeDOMapper.selectCountByUserIdAndNoteId(userId, noteId) > 0;
            collected = noteCollectionDOMapper.selectCountByUserIdAndNoteId(userId, noteId) > 0;
        }
        return Response.success(FindNoteIsLikedAndCollectedRspVO.builder()
                .noteId(noteId)
                .isLiked(liked)
                .isCollected(collected)
                .build());
    }

    /**
     * 个人主页已发布笔记列表。第一页优先使用 Redis，后续页使用 ID 游标查询。
     */
    @Override
    public Response<FindPublishedNoteListRspVO> findPublishedNoteList(FindPublishedNoteListReqVO requestVO) {
        Long userId = requestVO.getUserId();
        Long cursor = requestVO.getCursor();
        String cacheKey = RedisKeyConstants.buildPublishedNoteListKey(userId);

        if (Objects.isNull(cursor)) {
            String json = redisTemplate.opsForValue().get(cacheKey);
            if (StringUtils.isNotBlank(json)) {
                List<NoteItemRspVO> cachedNotes = JsonUtils.parseList(json, NoteItemRspVO.class).stream()
                        .sorted(Comparator.comparing(NoteItemRspVO::getNoteId).reversed())
                        .toList();
                setCurrentUserLikedState(cachedNotes);
                return Response.success(buildPublishedListResponse(cachedNotes));
            }
        }

        List<NoteDO> noteDOS = noteDOMapper.selectPublishedNoteListByUserIdAndCursor(userId, cursor);
        if (CollUtil.isEmpty(noteDOS)) {
            return Response.success(FindPublishedNoteListRspVO.builder()
                    .notes(Collections.emptyList()).nextCursor(null).build());
        }

        List<NoteItemRspVO> notes = noteDOS.stream().map(noteDO -> {
            String cover = StringUtils.isBlank(noteDO.getImgUris()) ? null
                    : StringUtils.split(noteDO.getImgUris(), ',')[0];
            return NoteItemRspVO.builder().noteId(noteDO.getId()).type(noteDO.getType())
                    .cover(cover).videoUri(noteDO.getVideoUri()).title(noteDO.getTitle())
                    .creatorId(noteDO.getCreatorId()).likeTotal("0").isLiked(false).build();
        }).collect(Collectors.toList());

        List<Long> noteIds = noteDOS.stream().map(NoteDO::getId).toList();
        // 用户资料和计数没有依赖关系，并行调用可减少列表接口总耗时。
        CompletableFuture<FindUserByIdRspDTO> userFuture = CompletableFuture.supplyAsync(
                () -> userRpcService.findById(userId), threadPoolTaskExecutor);
        CompletableFuture<List<FindNoteCountRspDTO>> countFuture = CompletableFuture.supplyAsync(
                () -> countRpcService.findByNoteIds(noteIds), threadPoolTaskExecutor);
        CompletableFuture.allOf(userFuture, countFuture).join();

        FindUserByIdRspDTO user = userFuture.join();
        if (Objects.nonNull(user)) {
            notes.forEach(note -> {
                note.setNickname(user.getNickName());
                note.setAvatar(user.getAvatar());
            });
        }
        List<FindNoteCountRspDTO> counts = countFuture.join();
        if (CollUtil.isNotEmpty(counts)) {
            Map<Long, FindNoteCountRspDTO> countMap = counts.stream()
                    .collect(Collectors.toMap(FindNoteCountRspDTO::getNoteId, value -> value));
            notes.forEach(note -> {
                FindNoteCountRspDTO count = countMap.get(note.getNoteId());
                note.setLikeTotal(count == null || count.getLikeTotal() == null ? "0"
                        : NumberUtils.formatNumberString(count.getLikeTotal()));
            });
        }
        setCurrentUserLikedState(notes);

        if (Objects.isNull(cursor)) {
            // 只缓存最常访问的第一页（约三屏），缓存一致性维护成本更低。
            long expireSeconds = 1800L + RandomUtil.randomInt(1800);
            redisTemplate.opsForValue().set(cacheKey, JsonUtils.toJsonString(notes),
                    expireSeconds, TimeUnit.SECONDS);
        }
        return Response.success(buildPublishedListResponse(notes));
    }

    private FindPublishedNoteListRspVO buildPublishedListResponse(List<NoteItemRspVO> notes) {
        Long nextCursor = notes.stream().map(NoteItemRspVO::getNoteId).min(Long::compareTo).orElse(null);
        return FindPublishedNoteListRspVO.builder().notes(notes).nextCursor(nextCursor).build();
    }

    /** 点赞状态属于当前访问者，不能永久写死在公共列表缓存中。 */
    private void setCurrentUserLikedState(List<NoteItemRspVO> notes) {
        Long currentUserId = LoginUserContextHolder.getUserId();
        if (Objects.isNull(currentUserId) || CollUtil.isEmpty(notes)) {
            notes.forEach(note -> note.setIsLiked(false));
            return;
        }
        List<Long> likedNoteIds = noteLikeDOMapper.selectNoteIdsByUserId(currentUserId);
        notes.forEach(note -> note.setIsLiked(likedNoteIds.contains(note.getNoteId())));
    }

    /** 发送 1 秒延迟消息完成第二次缓存删除。 */
    private void sendDelayDeletePublishedListCache(Long userId) {
        Message<String> message = MessageBuilder
                .withPayload(String.valueOf(userId))
                .build();
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELAY_DELETE_PUBLISHED_NOTE_LIST_CACHE,
                message, new SendCallback() {
                    @Override
                    public void onSuccess(SendResult sendResult) {
                        log.info("==> 延迟删除发布列表缓存消息发送成功, userId: {}", userId);
                    }

                    @Override
                    public void onException(Throwable throwable) {
                        log.error("==> 延迟删除发布列表缓存消息发送失败, userId: {}", userId, throwable);
                    }
                }, 3000, 1);
    }
}

