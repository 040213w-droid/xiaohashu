package com.quanxiaoha.xiaohashu.count.biz.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.count.biz.domain.dataobject.NoteCountDO;
import com.quanxiaoha.xiaohashu.count.biz.domain.mapper.NoteCountDOMapper;
import com.quanxiaoha.xiaohashu.count.biz.service.NoteCountService;
import com.quanxiaoha.xiaohashu.count.dto.req.FindNoteCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** 笔记计数批量查询实现。 */
@Service
public class NoteCountServiceImpl implements NoteCountService {

    private static final List<String> COUNT_FIELDS = List.of(
            RedisKeyConstants.FIELD_LIKE_TOTAL,
            RedisKeyConstants.FIELD_COLLECT_TOTAL,
            RedisKeyConstants.FIELD_COMMENT_TOTAL);

    @Resource
    private NoteCountDOMapper noteCountDOMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public Response<List<FindNoteCountRspDTO>> findByIds(FindNoteCountsByIdsReqDTO requestDTO) {
        List<Long> noteIds = requestDTO.getNoteIds();
        List<Object> cachedValues = readHashesByPipeline(noteIds);
        List<FindNoteCountRspDTO> result = new ArrayList<>(noteIds.size());
        List<Long> missingIds = new ArrayList<>();

        for (int i = 0; i < noteIds.size(); i++) {
            List<?> fields = cachedValues.size() > i && cachedValues.get(i) instanceof List<?>
                    ? (List<?>) cachedValues.get(i) : List.of();
            Long like = numberAt(fields, 0);
            Long collect = numberAt(fields, 1);
            Long comment = numberAt(fields, 2);
            if (like == null || collect == null || comment == null) {
                missingIds.add(noteIds.get(i));
            }
            result.add(FindNoteCountRspDTO.builder().noteId(noteIds.get(i))
                    .likeTotal(like).collectTotal(collect).commentTotal(comment).build());
        }

        if (!missingIds.isEmpty()) {
            Map<Long, NoteCountDO> databaseMap = noteCountDOMapper.selectByNoteIds(missingIds).stream()
                    .collect(Collectors.toMap(NoteCountDO::getNoteId, item -> item));
            // 数据库中还没有初始化记录的笔记也必须按 0 返回，不能让列表接口空指针。
            for (FindNoteCountRspDTO item : result) {
                if (item.getLikeTotal() != null && item.getCollectTotal() != null
                        && item.getCommentTotal() != null) {
                    continue;
                }
                NoteCountDO databaseValue = databaseMap.get(item.getNoteId());
                if (item.getLikeTotal() == null) {
                    item.setLikeTotal(databaseValue == null ? 0L : zero(databaseValue.getLikeTotal()));
                }
                if (item.getCollectTotal() == null) {
                    item.setCollectTotal(databaseValue == null ? 0L : zero(databaseValue.getCollectTotal()));
                }
                if (item.getCommentTotal() == null) {
                    item.setCommentTotal(databaseValue == null ? 0L : zero(databaseValue.getCommentTotal()));
                }
            }
            writeHashesByPipeline(result, missingIds);
        }
        return Response.success(result);
    }

    /** 使用 Pipeline 一次发送全部 Hash 查询命令，减少网络往返。 */
    private List<Object> readHashesByPipeline(List<Long> noteIds) {
        return redisTemplate.executePipelined(new SessionCallback<>() {
            @Override
            public Object execute(RedisOperations operations) {
                noteIds.forEach(noteId -> operations.opsForHash().multiGet(
                        RedisKeyConstants.buildCountNoteKey(noteId), COUNT_FIELDS));
                return null;
            }
        });
    }

    /** 将回源结果批量写回 Redis，并把过期时间打散在 30～60 分钟内。 */
    private void writeHashesByPipeline(List<FindNoteCountRspDTO> values, List<Long> missingIds) {
        Map<Long, FindNoteCountRspDTO> valueMap = values.stream()
                .collect(Collectors.toMap(FindNoteCountRspDTO::getNoteId, value -> value));
        redisTemplate.executePipelined(new SessionCallback<>() {
            @Override
            public Object execute(RedisOperations operations) {
                for (Long noteId : missingIds) {
                    FindNoteCountRspDTO value = valueMap.get(noteId);
                    Map<String, Long> countMap = new HashMap<>();
                    countMap.put(RedisKeyConstants.FIELD_LIKE_TOTAL, value.getLikeTotal());
                    countMap.put(RedisKeyConstants.FIELD_COLLECT_TOTAL, value.getCollectTotal());
                    countMap.put(RedisKeyConstants.FIELD_COMMENT_TOTAL, value.getCommentTotal());
                    String key = RedisKeyConstants.buildCountNoteKey(noteId);
                    operations.opsForHash().putAll(key, countMap);
                    operations.expire(key, 1800L + RandomUtil.randomInt(1800), TimeUnit.SECONDS);
                }
                return null;
            }
        });
    }

    private Long numberAt(List<?> values, int index) {
        if (values.size() <= index || Objects.isNull(values.get(index))) {
            return null;
        }
        Object value = values.get(index);
        return value instanceof Number ? ((Number) value).longValue() : Long.valueOf(String.valueOf(value));
    }

    private Long zero(Long value) {
        return value == null ? 0L : value;
    }
}
