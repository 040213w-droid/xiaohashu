package org.jiangsu.xiaohashu.auth.modle.vo.veriticationcode;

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
public class SendVerificationCodeReqVo {


    @NotNull(message = "手机号不能为空")
    @PhoneNumber  //自定义的一个注解
    private  String phone;

}
