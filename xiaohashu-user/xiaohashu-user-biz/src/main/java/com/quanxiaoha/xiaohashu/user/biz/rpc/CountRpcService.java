package com.quanxiaoha.xiaohashu.user.biz.rpc;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.api.CountFeignApi;
import com.quanxiaoha.xiaohashu.count.dto.req.FindUserCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindUserCountRspDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** 封装计数服务远程调用，避免业务层直接依赖 Feign 的响应细节。 */
@Component
public class CountRpcService {

    @Resource
    private CountFeignApi countFeignApi;

    public FindUserCountRspDTO findUserCountById(Long userId) {
        FindUserCountsByIdsReqDTO request = new FindUserCountsByIdsReqDTO();
        request.setIds(Collections.singletonList(userId));
        Response<List<FindUserCountRspDTO>> response = countFeignApi.findUserCountsByIds(request);
        if (Objects.isNull(response) || !response.isSuccess()
                || Objects.isNull(response.getData()) || response.getData().isEmpty()) {
            return null;
        }
        return response.getData().get(0);
    }
}
