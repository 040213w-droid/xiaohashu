package org.jiangsu.xiaohashu.auth.service;

import com.quanxiaoha.framework.common.response.Response;
import org.jiangsu.xiaohashu.auth.modle.vo.veriticationcode.SendVerificationCodeReqVo;

public interface VerificationCodeService {

    /**
     * 发送验证码
     */

    Response<?> send(SendVerificationCodeReqVo sendVerificationCodeReqVo);
}
