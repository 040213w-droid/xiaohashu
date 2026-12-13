package org.jiangsu.xiaohashu.auth.service;

import com.quanxiaoha.framework.common.response.Response;
import org.jiangsu.xiaohashu.auth.modle.vo.user.UpdatePasswordReqVO;
import org.jiangsu.xiaohashu.auth.modle.vo.user.UserLoginReqVO;
import org.springframework.web.bind.annotation.RequestBody;

public interface UserService {

    /**
     * 登陆与注册
     */
    Response<String> loginOrRegister(UserLoginReqVO userLoginReqVO);


    /**
     * 退出登录
     * @return
     */
    Response<?> logout();


    /**
     * 修改密码
     * @param updatePasswordReqVO
     * @return
     */
    Response<?> updatePassword(UpdatePasswordReqVO updatePasswordReqVO);
}
