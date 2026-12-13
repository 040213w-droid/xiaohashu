package com.quanxiaoha.xiaohashu.count.biz.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.quanxiaoha.framework.biz.operationlog.aspect.ApiOperationLog;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.biz.service.UserCountService;
import com.quanxiaoha.xiaohashu.count.dto.req.FindUserCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindUserCountRspDTO;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 计数服务内部 RPC 接口。
 */
@RestController
@RequestMapping("/count")
public class UserCountController {

    @Resource
    private UserCountService userCountService;

    /** 批量查询用户计数，供粉丝列表等下游业务组装数据。 */
    @PostMapping("/user/findByIds")
    @ApiOperationLog(description = "批量查询用户计数")
    @SentinelResource(value = "findUserCountData4Controller", blockHandler = "findByIdsBlockHandler")
    public Response<List<FindUserCountRspDTO>> findByIds(
            @Validated @RequestBody FindUserCountsByIdsReqDTO requestDTO) {
        return userCountService.findByIds(requestDTO);
    }

    /** Controller 层触发限流时返回全 0 计数，避免上游主页接口整体失败。 */
    public Response<List<FindUserCountRspDTO>> findByIdsBlockHandler(
            FindUserCountsByIdsReqDTO requestDTO, BlockException exception) {
        List<FindUserCountRspDTO> fallback = requestDTO.getIds().stream()
                .map(userId -> FindUserCountRspDTO.builder().userId(userId).fansTotal(0L)
                        .followingTotal(0L).noteTotal(0L).likeTotal(0L).collectTotal(0L).build())
                .toList();
        return Response.success(fallback);
    }
}
