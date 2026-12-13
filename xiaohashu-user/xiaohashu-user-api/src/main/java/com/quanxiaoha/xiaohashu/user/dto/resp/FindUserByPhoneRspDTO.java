package com.quanxiaoha.xiaohashu.user.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 按手机号查询用户的响应数据。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindUserByPhoneRspDTO {

    /** 用户主键 ID。 */
    private Long id;

    /** 已加密的密码，仅供认证服务进行密码校验。 */
    private String password;
}
