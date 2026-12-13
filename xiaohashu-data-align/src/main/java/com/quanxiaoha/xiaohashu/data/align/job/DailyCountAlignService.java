package com.quanxiaoha.xiaohashu.data.align.job;

import com.quanxiaoha.xiaohashu.data.align.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.DeleteMapper;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.SelectMapper;
import com.quanxiaoha.xiaohashu.data.align.domain.mapper.UpdateMapper;
import com.quanxiaoha.xiaohashu.data.align.rpc.SearchRpcService;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * 七类计数的公共对齐逻辑：分批读取、重算总数、更新计数与缓存、删除临时记录。
 */
@Service
public class DailyCountAlignService {

    private static final int BATCH_SIZE = 1000;

    @Resource
    private SelectMapper selectMapper;
    @Resource
    private UpdateMapper updateMapper;
    @Resource
    private DeleteMapper deleteMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private SearchRpcService searchRpcService;

    public int alignFollowing(String suffix) {
        return align(
                () -> selectMapper.selectBatchFromDataAlignFollowingCountTempTable(suffix, BATCH_SIZE),
                selectMapper::selectCountFromFollowingTableByUserId,
                updateMapper::updateUserFollowingTotalByUserId,
                id -> RedisKeyConstants.buildUserCountKey(id), RedisKeyConstants.FIELD_FOLLOWING_TOTAL,
                id -> { },
                ids -> deleteMapper.batchDeleteDataAlignFollowingCountTempTable(suffix, ids));
    }

    public int alignFans(String suffix) {
        return align(
                () -> selectMapper.selectBatchFromDataAlignFansCountTempTable(suffix, BATCH_SIZE),
                selectMapper::selectCountFromFansTableByUserId,
                updateMapper::updateUserFansTotalByUserId,
                id -> RedisKeyConstants.buildUserCountKey(id), RedisKeyConstants.FIELD_FANS_TOTAL,
                searchRpcService::rebuildUserDocument,
                ids -> deleteMapper.batchDeleteDataAlignFansCountTempTable(suffix, ids));
    }

    public int alignNoteCollect(String suffix) {
        return align(
                () -> selectMapper.selectBatchFromDataAlignNoteCollectCountTempTable(suffix, BATCH_SIZE),
                selectMapper::selectCountFromNoteCollectTableByNoteId,
                updateMapper::updateNoteCollectTotalByNoteId,
                id -> RedisKeyConstants.buildNoteCountKey(id), RedisKeyConstants.FIELD_COLLECT_TOTAL,
                searchRpcService::rebuildNoteDocument,
                ids -> deleteMapper.batchDeleteDataAlignNoteCollectCountTempTable(suffix, ids));
    }

    public int alignUserCollect(String suffix) {
        return align(
                () -> selectMapper.selectBatchFromDataAlignUserCollectCountTempTable(suffix, BATCH_SIZE),
                selectMapper::selectUserReceivedCollectCountByUserId,
                updateMapper::updateUserCollectTotalByUserId,
                id -> RedisKeyConstants.buildUserCountKey(id), RedisKeyConstants.FIELD_COLLECT_TOTAL,
                id -> { },
                ids -> deleteMapper.batchDeleteDataAlignUserCollectCountTempTable(suffix, ids));
    }

    public int alignUserLike(String suffix) {
        return align(
                () -> selectMapper.selectBatchFromDataAlignUserLikeCountTempTable(suffix, BATCH_SIZE),
                selectMapper::selectUserReceivedLikeCountByUserId,
                updateMapper::updateUserLikeTotalByUserId,
                id -> RedisKeyConstants.buildUserCountKey(id), RedisKeyConstants.FIELD_LIKE_TOTAL,
                id -> { },
                ids -> deleteMapper.batchDeleteDataAlignUserLikeCountTempTable(suffix, ids));
    }

    public int alignNotePublish(String suffix) {
        return align(
                () -> selectMapper.selectBatchFromDataAlignNotePublishCountTempTable(suffix, BATCH_SIZE),
                selectMapper::selectNotePublishCountByUserId,
                updateMapper::updateUserNoteTotalByUserId,
                id -> RedisKeyConstants.buildUserCountKey(id), RedisKeyConstants.FIELD_NOTE_TOTAL,
                searchRpcService::rebuildUserDocument,
                ids -> deleteMapper.batchDeleteDataAlignNotePublishCountTempTable(suffix, ids));
    }

    public int alignNoteLike(String suffix) {
        return align(
                () -> selectMapper.selectBatchFromDataAlignNoteLikeCountTempTable(suffix, BATCH_SIZE),
                selectMapper::selectCountFromNoteLikeTableByNoteId,
                updateMapper::updateNoteLikeTotalByNoteId,
                id -> RedisKeyConstants.buildNoteCountKey(id), RedisKeyConstants.FIELD_LIKE_TOTAL,
                searchRpcService::rebuildNoteDocument,
                ids -> deleteMapper.batchDeleteDataAlignNoteLikeCountTempTable(suffix, ids));
    }

    private int align(Supplier<List<Long>> batchQuery,
                      ToIntFunction<Long> countQuery,
                      BiFunction<Long, Integer, Integer> databaseUpdate,
                      java.util.function.Function<Long, String> redisKeyBuilder,
                      String redisField,
                      Consumer<Long> indexRebuild,
                      Consumer<List<Long>> batchDelete) {
        int processedTotal = 0;
        while (true) {
            List<Long> ids = batchQuery.get();
            if (ids == null || ids.isEmpty()) {
                return processedTotal;
            }
            for (Long id : ids) {
                int total = countQuery.applyAsInt(id);
                int updatedRows = databaseUpdate.apply(id, total);
                if (updatedRows > 0) {
                    updateCacheIfPresent(redisKeyBuilder.apply(id), redisField, total);
                }
                // 数据库计数落稳后再重建 ES 文档，确保搜索结果最终一致。
                // 即使 MySQL 判断新旧值相同并返回 0，也要重建索引，以便修复可能已经落后的 ES 文档。
                indexRebuild.accept(id);
            }
            batchDelete.accept(ids);
            processedTotal += ids.size();
        }
    }

    /** 只刷新已经存在的缓存，避免对齐任务批量制造冷数据缓存。 */
    private void updateCacheIfPresent(String redisKey, String field, int total) {
        if (Boolean.TRUE.equals(redisTemplate.hasKey(redisKey))) {
            redisTemplate.opsForHash().put(redisKey, field, total);
        }
    }
}
