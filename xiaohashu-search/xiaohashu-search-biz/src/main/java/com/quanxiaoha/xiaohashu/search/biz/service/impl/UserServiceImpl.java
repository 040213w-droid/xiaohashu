package com.quanxiaoha.xiaohashu.search.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.response.PageResponse;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.common.util.NumberUtils;
import com.quanxiaoha.xiaohashu.search.biz.domain.mapper.SelectMapper;
import com.quanxiaoha.xiaohashu.dto.RebuildUserDocumentReqDTO;
import com.quanxiaoha.xiaohashu.search.biz.index.UserIndex;
import com.quanxiaoha.xiaohashu.search.biz.model.vo.SearchUserReqVO;
import com.quanxiaoha.xiaohashu.search.biz.model.vo.SearchUserRspVO;
import com.quanxiaoha.xiaohashu.search.biz.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.search.fetch.subphase.highlight.HighlightBuilder;
import org.elasticsearch.search.sort.FieldSortBuilder;
import org.elasticsearch.search.sort.SortOrder;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 用户搜索业务实现，对应教程第 21.2～21.3 节。
 */
@Service
@Slf4j
public class UserServiceImpl implements UserService {

    @Resource
    private RestHighLevelClient restHighLevelClient;
    @Resource
    private SelectMapper selectMapper;

    /**
     * 同时搜索用户昵称和小哈书 ID，按粉丝数倒序返回。
     */
    @Override
    public PageResponse<SearchUserRspVO> searchUser(SearchUserReqVO searchUserReqVO) {
        String keyword = searchUserReqVO.getKeyword();
        Integer pageNo = searchUserReqVO.getPageNo() == null ? 1 : searchUserReqVO.getPageNo();

        SearchRequest searchRequest = new SearchRequest(UserIndex.NAME);
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();

        // multi_match 同时匹配昵称和小哈书 ID
        sourceBuilder.query(QueryBuilders.multiMatchQuery(
                keyword, UserIndex.FIELD_USER_NICKNAME, UserIndex.FIELD_USER_XIAOHASHU_ID));
        sourceBuilder.sort(new FieldSortBuilder(UserIndex.FIELD_USER_FANS_TOTAL)
                .order(SortOrder.DESC));

        int pageSize = 10;
        int from = (pageNo - 1) * pageSize;
        sourceBuilder.from(from);
        sourceBuilder.size(pageSize);

        // 昵称关键词使用 strong 标签高亮
        sourceBuilder.highlighter(new HighlightBuilder()
                .field(UserIndex.FIELD_USER_NICKNAME)
                .preTags("<strong>")
                .postTags("</strong>"));
        searchRequest.source(sourceBuilder);

        List<SearchUserRspVO> searchUserRspVOS = Lists.newArrayList();
        long total = 0L;
        try {
            log.info("==> SearchRequest: {}", searchRequest.source());
            SearchResponse searchResponse = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);
            total = searchResponse.getHits().getTotalHits().value;

            for (SearchHit hit : searchResponse.getHits()) {
                Map<String, Object> sourceAsMap = hit.getSourceAsMap();
                Integer noteTotal = integerValue(sourceAsMap.get(UserIndex.FIELD_USER_NOTE_TOTAL));
                Integer fansTotal = integerValue(sourceAsMap.get(UserIndex.FIELD_USER_FANS_TOTAL));

                String highlightedNickname = null;
                if (CollUtil.isNotEmpty(hit.getHighlightFields())
                        && hit.getHighlightFields().containsKey(UserIndex.FIELD_USER_NICKNAME)) {
                    highlightedNickname = hit.getHighlightFields()
                            .get(UserIndex.FIELD_USER_NICKNAME).fragments()[0].string();
                }

                searchUserRspVOS.add(SearchUserRspVO.builder()
                        .userId(longValue(sourceAsMap.get(UserIndex.FIELD_USER_ID)))
                        .nickname(stringValue(sourceAsMap.get(UserIndex.FIELD_USER_NICKNAME)))
                        .highlightNickname(highlightedNickname)
                        .avatar(stringValue(sourceAsMap.get(UserIndex.FIELD_USER_AVATAR)))
                        .xiaohashuId(stringValue(sourceAsMap.get(UserIndex.FIELD_USER_XIAOHASHU_ID)))
                        .noteTotal(noteTotal == null ? 0 : noteTotal)
                        .fansTotal(NumberUtils.formatNumberString(fansTotal == null ? 0 : fansTotal))
                        .build());
            }
        } catch (Exception exception) {
            log.error("==> 查询 Elasticsearch 异常", exception);
        }

        return PageResponse.success(searchUserRspVOS, pageNo, total);
    }

    /**
     * 重建用户文档
     *
     * @param rebuildUserDocumentReqDTO 重建用户文档请求
     * @return 通用响应
     */
    @Override
    public Response<Long> rebuildDocument(RebuildUserDocumentReqDTO rebuildUserDocumentReqDTO) {
        Long userId = rebuildUserDocumentReqDTO.getId();

        // 从数据库查询 Elasticsearch 索引数据
        List<Map<String, Object>> result = selectMapper.selectEsUserIndexData(userId);

        // 遍历查询结果，将每条记录同步到 Elasticsearch
        for (Map<String, Object> recordMap : result) {
            // 创建索引请求对象，指定索引名称
            IndexRequest indexRequest = new IndexRequest(UserIndex.NAME);
            // 设置文档 ID，使用记录中的主键 id 字段值
            indexRequest.id(String.valueOf(recordMap.get(UserIndex.FIELD_USER_ID)));
            // 设置文档内容
            indexRequest.source(recordMap);
            // 将数据写入 Elasticsearch 索引
            try {
                restHighLevelClient.index(indexRequest, RequestOptions.DEFAULT);
            } catch (IOException e) {
                log.error("==> 重建用户文档异常: ", e);
            }
        }
        return Response.success();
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
}
