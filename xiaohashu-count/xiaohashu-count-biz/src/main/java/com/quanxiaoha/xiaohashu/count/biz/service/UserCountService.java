package com.quanxiaoha.xiaohashu.count.biz.service;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.count.dto.req.FindUserCountsByIdsReqDTO;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindUserCountRspDTO;

import java.util.List;

/**
 * 用户计数查询服务。
 */
public interface UserCountService {

    Response<List<FindUserCountRspDTO>> findByIds(FindUserCountsByIdsReqDTO requestDTO);
}
