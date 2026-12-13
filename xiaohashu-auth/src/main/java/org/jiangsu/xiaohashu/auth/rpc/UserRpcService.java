package org.jiangsu.xiaohashu.auth.rpc;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.user.api.UserFeignApi;
import com.quanxiaoha.xiaohashu.user.dto.req.RegisterUserReqDTO;
import com.quanxiaoha.xiaohashu.user.dto.req.FindUserByPhoneReqDTO;
import com.quanxiaoha.xiaohashu.user.dto.req.UpdateUserPasswordReqDTO;
import com.quanxiaoha.xiaohashu.user.dto.resp.FindUserByPhoneRspDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/** 用户服务 RPC 调用层。 */
@Component
public class UserRpcService {
    @Resource private UserFeignApi userFeignApi;
    /** 调用用户服务注册用户。 */
    public Long registerUser(String phone) {
        Response<Long> response = userFeignApi.registerUser(RegisterUserReqDTO.builder().phone(phone).build());
        return response != null && response.isSuccess() ? response.getData() : null;
    }

    /**
     * 通过 Feign 调用用户服务查询用户，认证服务不再自行查询用户表。
     */
    public FindUserByPhoneRspDTO findUserByPhone(String phone) {
        Response<FindUserByPhoneRspDTO> response = userFeignApi.findByPhone(FindUserByPhoneReqDTO.builder().phone(phone).build());
        return response != null && response.isSuccess() ? response.getData() : null;
    }

    /**
     * 通过 Feign 调用用户服务更新已加密的密码。
     */
    public void updatePassword(String encodePassword) {
        userFeignApi.updatePassword(UpdateUserPasswordReqDTO.builder().encodePassword(encodePassword).build());
    }
}
