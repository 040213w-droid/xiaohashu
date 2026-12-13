package com.quanxiaoha.xiaohashu.count.biz.service.impl;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.biz.domain.dataobject.UserCountDO;
import com.quanxiaoha.xiaohashu.count.biz.domain.mapper.UserCountDOMapper;
import com.quanxiaoha.xiaohashu.count.biz.service.UserCountService;
import com.quanxiaoha.xiaohashu.count.dto.req.FindUserCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindUserCountRspDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 用户计数查询服务实现。
 */
@Service
public class UserCountServiceImpl implements UserCountService {

    @Resource
    private UserCountDOMapper userCountDOMapper;

    @Override
    @SentinelResource(value = "findUserCountData", blockHandler = "findByIdsBlockHandler")
    public Response<List<FindUserCountRspDTO>> findByIds(FindUserCountsByIdsReqDTO requestDTO) {
        List<UserCountDO> userCountDOS = userCountDOMapper.selectByUserIds(requestDTO.getIds());

        // RPC 只返回关系服务当前需要的字段，避免泄露无关数据并减少网络传输。
        List<FindUserCountRspDTO> responseData = userCountDOS.stream()
                .map(userCountDO -> FindUserCountRspDTO.builder()
                        .userId(userCountDO.getUserId())
                        .fansTotal(defaultZero(userCountDO.getFansTotal()))
                        .followingTotal(defaultZero(userCountDO.getFollowingTotal()))
                        .noteTotal(defaultZero(userCountDO.getNoteTotal()))
                        .likeTotal(defaultZero(userCountDO.getLikeTotal()))
                        .collectTotal(defaultZero(userCountDO.getCollectTotal()))
                        .build())
                .toList();
        return Response.success(responseData);
    }

    /** Service 层资源被限流时的兜底值。 */
    public Response<List<FindUserCountRspDTO>> findByIdsBlockHandler(
            FindUserCountsByIdsReqDTO requestDTO, BlockException exception) {
        return Response.success(requestDTO.getIds().stream()
                .map(userId -> FindUserCountRspDTO.builder().userId(userId).fansTotal(0L)
                        .followingTotal(0L).noteTotal(0L).likeTotal(0L).collectTotal(0L).build())
                .toList());
    }

    /** 历史数据字段若为 null，对外统一按 0 返回。 */
    private Long defaultZero(Long value) {
        return value == null ? 0L : value;
    }
}
