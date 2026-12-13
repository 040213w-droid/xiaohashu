package com.quanxiaoha.xiaohashu.user.relation.biz.rpc;

import cn.hutool.core.collection.CollUtil;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.api.CountFeignApi;
import com.quanxiaoha.xiaohashu.count.dto.req.FindUserCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindUserCountRspDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * 对计数服务 Feign 调用的业务封装。
 */
@Component
public class CountRpcService {

    @Resource
    private CountFeignApi countFeignApi;

    /**
     * 批量查询用户计数；远程业务失败或没有数据时返回空集合，调用方统一按 0 处理。
     */
    public List<FindUserCountRspDTO> findByIds(List<Long> userIds) {
        FindUserCountsByIdsReqDTO requestDTO = FindUserCountsByIdsReqDTO.builder()
                .ids(userIds)
                .build();
        Response<List<FindUserCountRspDTO>> response = countFeignApi.findUserCountsByIds(requestDTO);

        if (!response.isSuccess() || CollUtil.isEmpty(response.getData())) {
            return Collections.emptyList();
        }
        return response.getData();
    }
}
