package com.quanxiaoha.xiaohashu.note.biz.rpc;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.api.CountFeignApi;
import com.quanxiaoha.xiaohashu.count.dto.req.FindNoteCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/** 笔记服务调用计数服务的统一入口。 */
@Component
public class CountRpcService {
    @Resource
    private CountFeignApi countFeignApi;

    public List<FindNoteCountRspDTO> findByNoteIds(List<Long> noteIds) {
        Response<List<FindNoteCountRspDTO>> response = countFeignApi.findNoteCountsByIds(
                FindNoteCountsByIdsReqDTO.builder().noteIds(noteIds).build());
        return Objects.isNull(response) || !response.isSuccess() ? null : response.getData();
    }
}
