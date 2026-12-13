package com.quanxiaoha.xiaohashu.count.api;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.constant.ApiConstants;
import com.quanxiaoha.xiaohashu.count.dto.req.FindUserCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindUserCountRspDTO;
import com.quanxiaoha.xiaohashu.count.dto.req.FindNoteCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import com.quanxiaoha.xiaohashu.count.fallback.CountFeignApiFallback;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 计数服务对外提供的 Feign 接口。
 */
@FeignClient(name = ApiConstants.SERVICE_NAME, fallback = CountFeignApiFallback.class)
public interface CountFeignApi {

    String PREFIX = "/count";

    /** 批量查询用户的笔记数和粉丝数。 */
    @PostMapping(PREFIX + "/user/findByIds")
    Response<List<FindUserCountRspDTO>> findUserCountsByIds(
            @RequestBody FindUserCountsByIdsReqDTO requestDTO);

    /** 批量查询笔记维度计数。 */
    @PostMapping(PREFIX + "/notes/data")
    Response<List<FindNoteCountRspDTO>> findNoteCountsByIds(
            @RequestBody FindNoteCountsByIdsReqDTO requestDTO);
}
