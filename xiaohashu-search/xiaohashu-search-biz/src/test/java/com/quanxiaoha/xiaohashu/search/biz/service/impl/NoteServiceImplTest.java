package com.quanxiaoha.xiaohashu.search.biz.service.impl;

import com.quanxiaoha.xiaohashu.search.biz.enums.NoteSortTypeEnum;
import com.quanxiaoha.xiaohashu.search.biz.model.vo.SearchNoteReqVO;
import org.elasticsearch.action.search.SearchRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证教程第 21.2 节最关键的查询分支：指定排序和综合排序使用不同查询结构。
 */
class NoteServiceImplTest {

    @Test
    void specifiedSortShouldUseBoolQueryDirectly() {
        SearchNoteReqVO request = SearchNoteReqVO.builder()
                .keyword("壁纸")
                .pageNo(1)
                .type(0)
                .sort(NoteSortTypeEnum.LATEST.getCode())
                .build();

        SearchRequest searchRequest = new NoteServiceImpl().buildSearchRequest(request);
        String source = searchRequest.source().toString();

        assertTrue(source.contains("\"bool\""));
        assertTrue(source.contains("\"create_time\""));
        assertFalse(source.contains("\"function_score\""));
    }

    @Test
    void comprehensiveSortShouldUseFunctionScore() {
        SearchNoteReqVO request = SearchNoteReqVO.builder()
                .keyword("壁纸")
                .pageNo(1)
                .build();

        SearchRequest searchRequest = new NoteServiceImpl().buildSearchRequest(request);
        String source = searchRequest.source().toString();

        assertTrue(source.contains("\"function_score\""));
        assertTrue(source.contains("\"like_total\""));
        assertTrue(source.contains("\"collect_total\""));
        assertTrue(source.contains("\"comment_total\""));
    }
}
