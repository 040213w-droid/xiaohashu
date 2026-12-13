package org.jiangsu.xiaohashu.auth.controller;


import com.quanxiaoha.framework.biz.operationlog.aspect.ApiOperationLog;
import com.quanxiaoha.framework.common.response.Response;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.jiangsu.xiaohashu.auth.modle.vo.veriticationcode.SendVerificationCodeReqVo;
import org.jiangsu.xiaohashu.auth.service.VerificationCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;


@Slf4j

@RestController
public class VerificationCodeController {

    @Autowired
    private VerificationCodeService verificationCodeService;


    @PostMapping("/verification/code/send")
    @ApiOperationLog(description = "发送短信验证码")  //是一个自定义注解，通常配合 AOP 切面使用，作用是在方法执行前后自动记录操作日志。
    public Response<?> send(@Valid @RequestBody SendVerificationCodeReqVo sendVerificationCodeReqVo) {
        return verificationCodeService.send(sendVerificationCodeReqVo);
    }
}
