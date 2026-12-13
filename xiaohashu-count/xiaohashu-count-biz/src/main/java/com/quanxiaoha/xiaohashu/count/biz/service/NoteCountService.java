package com.quanxiaoha.xiaohashu.count.biz.service;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.dto.req.FindNoteCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;

import java.util.List;

/** 笔记维度计数查询服务。 */
public interface NoteCountService {
    Response<List<FindNoteCountRspDTO>> findByIds(FindNoteCountsByIdsReqDTO requestDTO);
}
