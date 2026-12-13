package com.quanxiaoha.xiaohashu.count.biz.controller;

import com.quanxiaoha.framework.biz.operationlog.aspect.ApiOperationLog;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.biz.service.NoteCountService;
import com.quanxiaoha.xiaohashu.count.dto.req.FindNoteCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 笔记计数查询接口。 */
@RestController
@RequestMapping("/count")
public class NoteCountController {
    @Resource
    private NoteCountService noteCountService;

    @PostMapping("/notes/data")
    @ApiOperationLog(description = "批量获取笔记计数数据")
    public Response<List<FindNoteCountRspDTO>> findNoteCounts(
            @Validated @RequestBody FindNoteCountsByIdsReqDTO requestDTO) {
        return noteCountService.findByIds(requestDTO);
    }
}
