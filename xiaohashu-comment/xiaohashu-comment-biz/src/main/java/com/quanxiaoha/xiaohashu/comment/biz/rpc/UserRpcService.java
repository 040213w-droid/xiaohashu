package com.quanxiaoha.xiaohashu.comment.biz.rpc;

import cn.hutool.core.collection.CollUtil;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.user.api.UserFeignApi;
import com.quanxiaoha.xiaohashu.user.dto.req.FindUsersByIdsReqDTO;
import com.quanxiaoha.xiaohashu.user.dto.resp.FindUserByIdRspDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;
import java.util.List;

/** 用户 RPC 门面，集中处理空集合和远程失败。 */
@Component
public class UserRpcService {
    @Resource
    private UserFeignApi userFeignApi;

    public List<FindUserByIdRspDTO> findByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) return List.of();
        Response<List<FindUserByIdRspDTO>> response = userFeignApi.findByIds(
                FindUsersByIdsReqDTO.builder().ids(ids.stream().distinct().toList()).build());
        return response != null && response.isSuccess() && response.getData() != null
                ? response.getData() : List.of();
    }
}
