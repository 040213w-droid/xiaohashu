package org.jiangsu.xiaohashu.auth.controller;

import com.quanxiaoha.framework.biz.operationlog.aspect.ApiOperationLog;
import com.quanxiaoha.framework.common.response.Response;
import jakarta.annotation.Resource;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jiangsu.xiaohashu.auth.modle.vo.user.UpdatePasswordReqVO;
import org.jiangsu.xiaohashu.auth.modle.vo.user.UserLoginReqVO;
import org.jiangsu.xiaohashu.auth.service.UserService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;


@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@RestController
@Slf4j
public class User {
    @Resource
    private UserService userService;

    @PostMapping("/login")
    @ApiOperationLog(description = "用户登录/注册")
    public Response<String> loginAndRegister(@Validated @RequestBody UserLoginReqVO userLoginReqVO) {
        return userService.loginOrRegister(userLoginReqVO);
    }



    /**
     * 账号登出
     * @return
     */
    @PostMapping("/logout")
    //(@RequestHeader 从请求头中读取，然后注入到方法参数 userId 中
    public Response<?> logout() {
        return userService.logout();
    }

    /**
     * 修改密码
     * @param updatePasswordReqVO
     * @return
     */
    @PostMapping("/password/update")
    @ApiOperationLog(description = "修改密码")
    public Response<?> updatePassword(@Validated @RequestBody UpdatePasswordReqVO updatePasswordReqVO) {
        return userService.updatePassword(updatePasswordReqVO);
    }





}

