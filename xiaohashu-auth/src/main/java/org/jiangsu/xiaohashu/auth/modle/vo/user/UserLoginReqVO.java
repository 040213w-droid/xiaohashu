package org.jiangsu.xiaohashu.auth.modle.vo.user;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.quanxiaoha.framework.common.vaildator.PhoneNumber;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserLoginReqVO {

    @PhoneNumber
    @NotNull(message = "手机号不能为空")
    private String phone;

    private String code;

    private String password;

    @JsonAlias("type")
    @NotNull(message = "登录方式不能为空")
    private Integer loginType;
}
