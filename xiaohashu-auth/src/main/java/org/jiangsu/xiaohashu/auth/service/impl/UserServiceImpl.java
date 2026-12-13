package org.jiangsu.xiaohashu.auth.service.impl;

import cn.dev33.satoken.stp.SaTokenInfo;
import cn.dev33.satoken.stp.StpUtil;

import com.alibaba.nacos.shaded.com.google.common.base.Preconditions;
import com.alibaba.nacos.shaded.com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.enums.DeletedEnum;
import com.quanxiaoha.framework.common.enums.StatusEnum;
import com.quanxiaoha.framework.common.exception.BizException;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.common.util.JsonUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jiangsu.xiaohashu.auth.constant.RedisKeyConstants;
import org.jiangsu.xiaohashu.auth.constant.RoleConstants;
import org.jiangsu.xiaohashu.auth.domain.dataobject.RoleDO;
import org.jiangsu.xiaohashu.auth.domain.dataobject.UserDO;
import org.jiangsu.xiaohashu.auth.domain.dataobject.UserRoleDO;
import org.jiangsu.xiaohashu.auth.domain.mapper.RoleDOMapper;
import org.jiangsu.xiaohashu.auth.domain.mapper.UserDOMapper;
import org.jiangsu.xiaohashu.auth.domain.mapper.UserRoleDOMapper;
import org.jiangsu.xiaohashu.auth.enums.LoginTypeEnum;
import org.jiangsu.xiaohashu.auth.enums.ResponseCodeEnum;
import org.jiangsu.xiaohashu.auth.filter.LoginUserContextHolder;
import org.jiangsu.xiaohashu.auth.modle.vo.user.UpdatePasswordReqVO;
import org.jiangsu.xiaohashu.auth.modle.vo.user.UserLoginReqVO;
import org.jiangsu.xiaohashu.auth.service.UserService;
import org.jiangsu.xiaohashu.auth.rpc.UserRpcService;
import com.quanxiaoha.xiaohashu.user.dto.resp.FindUserByPhoneRspDTO;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * 用户服务实现类
 */
@Service
@Slf4j
public class UserServiceImpl implements UserService {

    @Resource
    private UserDOMapper userDOMapper;

    @Resource
    private UserRoleDOMapper userRoleDOMapper;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private TransactionTemplate transactionTemplate;

    @Resource
    private RoleDOMapper roleDOMapper;

    @Resource
    private PasswordEncoder passwordEncoder;

    @Resource
    private UserRpcService userRpcService;
    /**
     * 登录与注册
     *
     * @param userLoginReqVO 用户登录请求参数
     * @return Sa-Token 登录令牌
     */
    @Override
    public Response<String> loginOrRegister(UserLoginReqVO userLoginReqVO) {
        // 获取手机号和登录方式
        String phone = userLoginReqVO.getPhone();
        Integer type = userLoginReqVO.getLoginType();

        LoginTypeEnum loginTypeEnum = LoginTypeEnum.valueOf(type);

        // 登录类型错误
        if (Objects.isNull(loginTypeEnum)) {
            throw new BizException(ResponseCodeEnum.LOGIN_TYPE_ERROR);
        }

        Long userId = null;

        // 判断登录方式
        switch (loginTypeEnum) {
            case VERIFICATION_CODE:
                // 验证码登录
                String verificationCode = userLoginReqVO.getCode();

               //校验入参验证码是否为空 使用了 Preconditions 代替if else 判断
                Preconditions.checkArgument(StringUtils.isNotBlank(verificationCode), "验证码不能为空");

                userId = loginOrRegisterByVerificationCode(phone, userLoginReqVO.getCode());
                break;
            case PASSWORD:
                // 密码登录
                String password = userLoginReqVO.getPassword();
                // RPC：由用户服务按手机号查询用户信息。
                FindUserByPhoneRspDTO userDO1 = userRpcService.findUserByPhone(phone);

                // 判断该手机号是否注册
                if (Objects.isNull(userDO1)) {
                    throw new BizException(ResponseCodeEnum.USER_NOT_FOUND);
                }

                // 拿到密文密码
                String encodePassword = userDO1.getPassword();

                // 匹配密码是否一致
                boolean isPasswordCorrect = passwordEncoder.matches(password, encodePassword);

                // 如果不正确，则抛出业务异常，提示用户名或者密码不正确
                if (!isPasswordCorrect) {
                    throw new BizException(ResponseCodeEnum.PHONE_OR_PASSWORD_ERROR);
                }

                userId = userDO1.getId();
                break;
            default:
                return Response.fail(ResponseCodeEnum.PARAM_NOT_VALID);
        }

        // Sa-Token 登录用户，入参为用户 ID
        StpUtil.login(userId);

        // 获取 Token 令牌
        SaTokenInfo tokenInfo = StpUtil.getTokenInfo();

        // 返回 Token 令牌
        return Response.success(tokenInfo.tokenValue);
    }

    /**
     * 手机号验证码登录或注册。
     *
     * @param phone 手机号
     * @param verificationCode 用户输入的验证码
     * @return 用户 ID
     */
    private Long loginOrRegisterByVerificationCode(String phone, String verificationCode) {
        // 构建验证码 Redis Key
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);

        // Redis 中的历史数据或其他客户端可能把验证码写成数字，不能直接强转 String。
        // 使用 Objects.toString 统一比较格式，同时保留 null 以区分“验证码不存在”。
        Object cachedCode = redisTemplate.opsForValue().get(key);
        String sentCode = Objects.toString(cachedCode, null);

        // 判断用户提交的验证码与 Redis 中的验证码是否一致
        if (!StringUtils.equals(verificationCode, sentCode)) {
            throw new BizException(ResponseCodeEnum.VERIFICATION_CODE_ERROR);
        }

        //删除验证码
        redisTemplate.delete(key);

        // RPC：认证服务不再直接查询用户表。
        FindUserByPhoneRspDTO userDO = userRpcService.findUserByPhone(phone);
        log.info("==> 用户是否注册, phone: {}, userDO: {}", phone, JsonUtils.toJsonString(userDO));

        // 若用户未注册，则系统自动注册该用户
        if (Objects.isNull(userDO)) {
            Long userIdTmp = userRpcService.registerUser(phone);
            if (Objects.isNull(userIdTmp)) {
                throw new BizException(ResponseCodeEnum.LOGIN_FAIL);
            }
            return userIdTmp;
        }

        // 已注册，直接返回用户 ID
        return userDO.getId();
    }

    /**
     * 系统自动注册用户
     *
     * @param phone 手机号
     * @return 新注册用户 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long registerUser(String phone) {

        return transactionTemplate.execute(status -> {
        try {
            // 获取全局自增的小哈书 ID
            Long xiaohashuId = redisTemplate.opsForValue().increment(RedisKeyConstants.XIAOHASHU_ID_GENERATOR_KEY);
            Date now = new Date();

            // 构建用户数据
            UserDO userDO = UserDO.builder()
                    .phone(phone)
                    .xiaohashuId(String.valueOf(xiaohashuId))
                    .nickname("小哈薯" + xiaohashuId)
                    .status(StatusEnum.ENABLE.getValue().byteValue())
                    .createTime(now)
                    .updateTime(now)
                    .isDeleted(DeletedEnum.NO.getValue())
                    .build();

            // 添加用户入库
            userDOMapper.insertSelective(userDO);

            // 获取刚刚添加入库的用户 ID
            Long userId = userDO.getId();

            // 给该用户分配默认角色
            UserRoleDO userRoleDO = UserRoleDO.builder()
                    .userId(userId)
                    .roleId(RoleConstants.COMMON_USER_ID)
                    .createTime(LocalDateTime.now())
                    .updateTime(LocalDateTime.now())
                    .isDeleted(DeletedEnum.NO.getValue())
                    .build();
            userRoleDOMapper.insertSelective(userRoleDO);
            RoleDO roleDO = roleDOMapper.selectByPrimaryKey(RoleConstants.COMMON_USER_ID);

            // 将该用户的角色 ID 存入 Redis 中，指定初始容量为 1，这样可以减少在扩容时的性能开销
            List<String> roles = new ArrayList<>(1);
            roles.add(roleDO.getRoleKey());

            String userRolesKey = RedisKeyConstants.buildUserRoleKey(userId);
            redisTemplate.opsForValue().set(userRolesKey, JsonUtils.toJsonString(roles));

            return userId;
        } catch (Exception e) {
            status.setRollbackOnly();// 设置回滚
            log.error("==> 系统注册用户异常  ，",e);
            throw new RuntimeException(e);
        }
        });
    }

    /**
     * 退出登录
     * @return
     */
    @Override
    public Response<?> logout() {
        Long userId = LoginUserContextHolder.getUserId();
        //退出登录(指定用户 Id) Sa-Token 已经把退出登录的底层逻辑封装好了。
        StpUtil.logout(userId);

        return Response.success();
    }


    /**
     * 修改密码
     *
     * @param updatePasswordReqVO
     * @return
     */
    @Override
    public Response<?> updatePassword(UpdatePasswordReqVO updatePasswordReqVO) {
        // 新密码
        String newPassword = updatePasswordReqVO.getNewPassword();
        // 密码加密
        String encodePassword = passwordEncoder.encode(newPassword);

        // RPC：由用户服务更新密码，认证服务不再操作用户表。
        userRpcService.updatePassword(encodePassword);

        return Response.success();
    }
}
