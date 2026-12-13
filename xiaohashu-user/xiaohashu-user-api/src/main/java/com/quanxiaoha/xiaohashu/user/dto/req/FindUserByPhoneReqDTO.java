package com.quanxiaoha.xiaohashu.user.dto.req;

import com.quanxiaoha.framework.common.vaildator.PhoneNumber;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 按手机号查询用户的请求参数。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindUserByPhoneReqDTO {

    /** 待查询的手机号。 */
    @NotBlank(message = "手机号不能为空")
    @PhoneNumber
    private String phone;
}
