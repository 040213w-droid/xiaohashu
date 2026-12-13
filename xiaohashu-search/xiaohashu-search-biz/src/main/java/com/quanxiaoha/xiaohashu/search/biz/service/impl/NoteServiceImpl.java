package com.quanxiaoha.xiaohashu.search.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.constant.DateConstants;
import com.quanxiaoha.framework.common.response.PageResponse;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.common.util.DateUtils;
import com.quanxiaoha.framework.common.util.NumberUtils;
import com.quanxiaoha.xiaohashu.search.biz.domain.mapper.SelectMapper;
import com.quanxiaoha.xiaohashu.dto.RebuildNoteDocumentReqDTO;
import com.quanxiaoha.xiaohashu.search.biz.enums.NotePublishTimeRangeEnum;
import com.quanxiaoha.xiaohashu.search.biz.enums.NoteSortTypeEnum;
import com.quanxiaoha.xiaohashu.search.biz.index.NoteIndex;
import com.quanxiaoha.xiaohashu.search.biz.model.vo.SearchNoteReqVO;
import com.quanxiaoha.xiaohashu.search.biz.model.vo.SearchNoteRspVO;
import com.quanxiaoha.xiaohashu.search.biz.service.NoteService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.action.bulk.BulkRequest;
import org.elasticsearch.action.bulk.BulkResponse;
import org.elasticsearch.action.support.WriteRequest;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.common.lucene.search.function.CombineFunction;
import org.elasticsearch.common.lucene.search.function.FieldValueFactorFunction;
import org.elasticsearch.common.lucene.search.function.FunctionScoreQuery;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.index.query.functionscore.FieldValueFactorFunctionBuilder;
import org.elasticsearch.index.query.functionscore.FunctionScoreQueryBuilder;
import org.elasticsearch.index.reindex.DeleteByQueryRequest;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.search.fetch.subphase.highlight.HighlightBuilder;
import org.elasticsearch.search.sort.FieldSortBuilder;
import org.elasticsearch.search.sort.SortOrder;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 笔记搜索业务实现。
 *
 * <p>类名、查询构建顺序与教程第 21.1～21.3 节保持一致，便于按教程逐段断点学习。</p>
 */
@Service
@Slf4j
public class NoteServiceImpl implements NoteService {

    @Resource
    private RestHighLevelClient restHighLevelClient;
    @Resource
    private SelectMapper selectMapper;

    /**
     * 按关键词搜索笔记，并动态组合类型、时间范围与排序条件。
     *
     * @param searchNoteReqVO 搜索条件
     * @return 分页搜索结果
     */
    @Override
    public PageResponse<SearchNoteRspVO> searchNote(SearchNoteReqVO searchNoteReqVO) {

        SearchRequest searchRequest = buildSearchRequest(searchNoteReqVO);
        Integer pageNo = searchNoteReqVO.getPageNo() == null ? 1 : searchNoteReqVO.getPageNo();

        List<SearchNoteRspVO> searchNoteRspVOS = Lists.newArrayList();
        long total = 0L;
        try {
            log.info("==> SearchRequest: {}", searchRequest.source());
            SearchResponse searchResponse = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);
            total = searchResponse.getHits().getTotalHits().value;

            for (SearchHit hit : searchResponse.getHits()) {
                Map<String, Object> sourceAsMap = hit.getSourceAsMap();

                String title = stringValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_TITLE));
                String highlightedTitle = null;
                if (CollUtil.isNotEmpty(hit.getHighlightFields())
                        && hit.getHighlightFields().containsKey(NoteIndex.FIELD_NOTE_TITLE)) {
                    highlightedTitle = hit.getHighlightFields()
                            .get(NoteIndex.FIELD_NOTE_TITLE).fragments()[0].string();
                }

                // ES 中时间字段按 mapping 的 yyyy-MM-dd HH:mm:ss 格式保存
                String updateTime = formatRelativeTime(
                        stringValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_UPDATE_TIME)));
                Integer likeTotal = integerValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_LIKE_TOTAL));
                Integer commentTotal = integerValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_COMMENT_TOTAL));
                Integer collectTotal = integerValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_COLLECT_TOTAL));

                searchNoteRspVOS.add(SearchNoteRspVO.builder()
                        .noteId(longValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_ID)))
                        .creatorId(longValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_CREATOR_ID)))
                        .cover(stringValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_COVER)))
                        .title(title)
                        .highlightTitle(highlightedTitle)
                        .avatar(stringValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_AVATAR)))
                        .nickname(stringValue(sourceAsMap.get(NoteIndex.FIELD_NOTE_NICKNAME)))
                        .updateTime(updateTime)
                        .likeTotal(NumberUtils.formatNumberString(defaultZero(likeTotal)))
                        .commentTotal(NumberUtils.formatNumberString(defaultZero(commentTotal)))
                        .collectTotal(NumberUtils.formatNumberString(defaultZero(collectTotal)))
                        .build());
            }
        } catch (IOException exception) {
            log.error("==> 查询 Elasticsearch 异常", exception);
        }

        return PageResponse.success(searchNoteRspVOS, pageNo, total);
    }

    /**
     * 按教程顺序构建 Elasticsearch 请求；拆出此方法便于直接查看和测试最终 DSL。
     */
    SearchRequest buildSearchRequest(SearchNoteReqVO searchNoteReqVO) {
        // 查询关键词
        String keyword = searchNoteReqVO.getKeyword();
        // 当前页码，未传时默认查询第一页
        Integer pageNo = searchNoteReqVO.getPageNo() == null ? 1 : searchNoteReqVO.getPageNo();
        // 笔记类型：null 表示不过滤，0 图文，1 视频
        Integer type = searchNoteReqVO.getType();
        // 排序类型：null 表示综合排序
        Integer sort = searchNoteReqVO.getSort();
        // 发布时间范围：null 表示不限
        Integer publishTimeRange = searchNoteReqVO.getPublishTimeRange();

        // 构建 SearchRequest，指定查询 note 索引
        SearchRequest searchRequest = new SearchRequest(NoteIndex.NAME);
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();

        // 标题权重为 2，话题权重默认为 1
        BoolQueryBuilder boolQueryBuilder = QueryBuilders.boolQuery()
                .must(QueryBuilders.multiMatchQuery(keyword)
                        .field(NoteIndex.FIELD_NOTE_TITLE, 2.0f)
                        .field(NoteIndex.FIELD_NOTE_TOPIC));

        // 用户选择了笔记类型时，使用 filter 精确过滤，不参与相关性评分
        if (Objects.nonNull(type)) {
            boolQueryBuilder.filter(QueryBuilders.termQuery(NoteIndex.FIELD_NOTE_TYPE, type));
        }

        // 按发布时间范围过滤
        NotePublishTimeRangeEnum timeRangeEnum = NotePublishTimeRangeEnum.valueOf(publishTimeRange);
        if (Objects.nonNull(timeRangeEnum)) {
            LocalDateTime endTime = LocalDateTime.now();
            LocalDateTime startTime = switch (timeRangeEnum) {
                case DAY -> endTime.minusDays(1);
                case WEEK -> endTime.minusWeeks(1);
                case HALF_YEAR -> endTime.minusMonths(6);
            };
            boolQueryBuilder.filter(QueryBuilders.rangeQuery(NoteIndex.FIELD_NOTE_CREATE_TIME)
                    .gte(DateUtils.localDateTime2String(startTime))
                    .lte(DateUtils.localDateTime2String(endTime)));
        }

        // 教程中的关键分支：指定排序时直接使用 bool 查询；未指定时才计算综合评分
        NoteSortTypeEnum sortTypeEnum = NoteSortTypeEnum.valueOf(sort);
        if (Objects.nonNull(sortTypeEnum)) {
            switch (sortTypeEnum) {
                case LATEST -> sourceBuilder.sort(new FieldSortBuilder(NoteIndex.FIELD_NOTE_CREATE_TIME)
                        .order(SortOrder.DESC));
                case MOST_LIKE -> sourceBuilder.sort(new FieldSortBuilder(NoteIndex.FIELD_NOTE_LIKE_TOTAL)
                        .order(SortOrder.DESC));
                case MOST_COMMENT -> sourceBuilder.sort(new FieldSortBuilder(NoteIndex.FIELD_NOTE_COMMENT_TOTAL)
                        .order(SortOrder.DESC));
                case MOST_COLLECT -> sourceBuilder.sort(new FieldSortBuilder(NoteIndex.FIELD_NOTE_COLLECT_TOTAL)
                        .order(SortOrder.DESC));
            }
            sourceBuilder.query(boolQueryBuilder);
        } else {
            sourceBuilder.sort(new FieldSortBuilder("_score").order(SortOrder.DESC));
            FunctionScoreQueryBuilder.FilterFunctionBuilder[] scoreFunctions = {
                    scoreFactor(NoteIndex.FIELD_NOTE_LIKE_TOTAL, 0.5f),
                    scoreFactor(NoteIndex.FIELD_NOTE_COLLECT_TOTAL, 0.3f),
                    scoreFactor(NoteIndex.FIELD_NOTE_COMMENT_TOTAL, 0.2f)
            };
            FunctionScoreQueryBuilder functionScoreQueryBuilder = QueryBuilders
                    .functionScoreQuery(boolQueryBuilder, scoreFunctions)
                    .scoreMode(FunctionScoreQuery.ScoreMode.SUM)
                    .boostMode(CombineFunction.SUM);
            sourceBuilder.query(functionScoreQueryBuilder);
        }

        // from + size 为教程阶段的普通分页写法
        int pageSize = 10;
        int from = (pageNo - 1) * pageSize;
        sourceBuilder.from(from);
        sourceBuilder.size(pageSize);

        // 标题关键词使用 strong 标签包裹，交给前端显示高亮
        sourceBuilder.highlighter(new HighlightBuilder()
                .field(NoteIndex.FIELD_NOTE_TITLE)
                .preTags("<strong>")
                .postTags("</strong>"));
        searchRequest.source(sourceBuilder);
        return searchRequest;
    }

    /**
     * 重建笔记文档
     *
     * @param rebuildNoteDocumentReqDTO 重建笔记文档请求
     * @return 通用响应
     */
    @Override
    public Response<Long> rebuildDocument(RebuildNoteDocumentReqDTO rebuildNoteDocumentReqDTO) {
        Long noteId = rebuildNoteDocumentReqDTO.getId();

        // 从数据库查询 Elasticsearch 索引数据
        List<Map<String, Object>> result = selectMapper.selectEsNoteIndexData(noteId, null);

        // 遍历查询结果，将每条记录同步到 Elasticsearch
        for (Map<String, Object> recordMap : result) {
            // 创建索引请求对象，指定索引名称
            IndexRequest indexRequest = new IndexRequest(NoteIndex.NAME);
            // 设置文档 ID，使用记录中的主键 id 字段值
            indexRequest.id(String.valueOf(recordMap.get(NoteIndex.FIELD_NOTE_ID)));
            // 设置文档内容
            indexRequest.source(recordMap);
            // 将数据写入 Elasticsearch 索引
            try {
                restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
            } catch (IOException e) {
                log.error("==> 重建笔记文档失败: ", e);
            }
        }
        return Response.success();
    }

    /**
     * 全量重建搜索文档。
     *
     * <p>先读取 MySQL 快照，再清空旧文档并批量写回，可以移除数据库中已删除、
     * 但因历史 Canal 配置问题残留在 Elasticsearch 的脏文档。</p>
     */
    @Override
    public Response<Long> rebuildAllDocuments() {
        List<Map<String, Object>> records = selectMapper.selectEsNoteIndexData(null, null);
        try {
            DeleteByQueryRequest deleteRequest = new DeleteByQueryRequest(NoteIndex.NAME);
            deleteRequest.setQuery(QueryBuilders.matchAllQuery());
            deleteRequest.setRefresh(true);
            restHighLevelClient.deleteByQuery(deleteRequest, RequestOptions.DEFAULT);

            if (CollUtil.isNotEmpty(records)) {
                BulkRequest bulkRequest = new BulkRequest();
                bulkRequest.setRefreshPolicy(WriteRequest.RefreshPolicy.WAIT_UNTIL);
                for (Map<String, Object> record : records) {
                    bulkRequest.add(new IndexRequest(NoteIndex.NAME)
                            .id(String.valueOf(record.get(NoteIndex.FIELD_NOTE_ID)))
                            .source(record));
                }
                BulkResponse bulkResponse = restHighLevelClient.bulk(bulkRequest, RequestOptions.DEFAULT);
                if (bulkResponse.hasFailures()) {
                    throw new IOException("批量写入 Elasticsearch 失败：" + bulkResponse.buildFailureMessage());
                }
            }
            log.info("==> 全量重建笔记索引完成，共 {} 条", records.size());
            return Response.success((long) records.size());
        } catch (IOException exception) {
            log.error("==> 全量重建笔记索引失败", exception);
            throw new IllegalStateException("全量重建笔记索引失败", exception);
        }
    }

    private static FunctionScoreQueryBuilder.FilterFunctionBuilder scoreFactor(String field, float factor) {
        return new FunctionScoreQueryBuilder.FilterFunctionBuilder(
                new FieldValueFactorFunctionBuilder(field)
                        .factor(factor)
                        .modifier(FieldValueFactorFunction.Modifier.SQRT)
                        .missing(0));
    }

    private static String formatRelativeTime(String updateTime) {
        if (updateTime == null) {
            return null;
        }
        try {
            LocalDateTime dateTime = LocalDateTime.parse(updateTime, DateConstants.DATE_FORMAT_Y_M_D_H_M_S);
            return DateUtils.formatRelativeTime(dateTime);
        } catch (RuntimeException exception) {
            // 历史脏数据格式不正确时保留原值，避免整页搜索失败
            log.warn("无法解析笔记更新时间: {}", updateTime);
            return updateTime;
        }
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Integer integerValue(Object value) {
        return value instanceof Number number ? number.intValue() : null;
    }

    private static Long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : null;
    }

    private static int defaultZero(Integer value) {
        return value == null ? 0 : value;
    }
}
