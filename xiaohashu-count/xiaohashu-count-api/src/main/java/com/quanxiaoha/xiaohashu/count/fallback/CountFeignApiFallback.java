package com.quanxiaoha.xiaohashu.count.fallback;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.api.CountFeignApi;
import com.quanxiaoha.xiaohashu.count.dto.req.FindNoteCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.req.FindUserCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindUserCountRspDTO;
import org.springframework.stereotype.Component;

import java.util.List;

/** 计数服务不可用或熔断时返回默认值，让主页和列表仍可正常展示。 */
@Component
public class CountFeignApiFallback implements CountFeignApi {
    @Override
    public Response<List<FindUserCountRspDTO>> findUserCountsByIds(FindUserCountsByIdsReqDTO requestDTO) {
        return Response.success(requestDTO.getIds().stream()
                .map(userId -> FindUserCountRspDTO.builder().userId(userId).fansTotal(0L)
                        .followingTotal(0L).noteTotal(0L).likeTotal(0L).collectTotal(0L).build())
                .toList());
    }

    @Override
    public Response<List<FindNoteCountRspDTO>> findNoteCountsByIds(FindNoteCountsByIdsReqDTO requestDTO) {
        return Response.success(requestDTO.getNoteIds().stream()
                .map(noteId -> FindNoteCountRspDTO.builder().noteId(noteId).likeTotal(0L)
                        .collectTotal(0L).commentTotal(0L).build())
                .toList());
    }
}
