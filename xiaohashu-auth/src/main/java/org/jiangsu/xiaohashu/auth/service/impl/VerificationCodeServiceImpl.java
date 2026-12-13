package org.jiangsu.xiaohashu.auth.service.impl;

import com.quanxiaoha.framework.common.exception.BizException;
import com.quanxiaoha.framework.common.response.Response;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.jiangsu.xiaohashu.auth.constant.RedisKeyConstants;
import org.jiangsu.xiaohashu.auth.enums.ResponseCodeEnum;
import org.jiangsu.xiaohashu.auth.modle.vo.veriticationcode.SendVerificationCodeReqVo;
import org.jiangsu.xiaohashu.auth.service.VerificationCodeService;
import org.jiangsu.xiaohashu.auth.sms.AliyunSmsHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;


@Service
@Slf4j

public class VerificationCodeServiceImpl implements VerificationCodeService {

    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    @Autowired
    private AliyunSmsHelper aliyunSmsHelper;
    @Autowired
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    /**
     * 发送验证码
     *
     * @param sendVerificationCodeReqVo
     */
    @Override
    public Response<?> send(SendVerificationCodeReqVo sendVerificationCodeReqVo) {
        //手机号
        String phone = sendVerificationCodeReqVo.getPhone();

        //构造验证码  redis key
        String key = RedisKeyConstants.buildVerificationCodeKey(phone);

        //判断是否已发送验证码
        if (redisTemplate.hasKey(key)) {
            //验证码已发送过
            throw  new BizException(ResponseCodeEnum.VERIFICATION_CODE_SEND_FREQUENTLY);
        }

        //生成验证码
        String verificationCode = RandomStringUtils.randomNumeric(6);
        log.info("==> 验证码: {}", verificationCode);

        // 调用第三方短信发送服务
        threadPoolTaskExecutor.submit(() -> {
            String signName = "阿里云短信测试";
            String templateCode = "SMS_154950909";
            String templateParam = String.format("{\"code\":\"%s\"}", verificationCode);
            aliyunSmsHelper.sendMessage(signName, templateCode, phone, templateParam);
        });

        log.info("==> 手机号: {}, 已发送验证码：【{}】", phone, verificationCode);

        // 存储验证码到 redis, 并设置过期时间为 3 分钟
        redisTemplate.opsForValue().set(key, verificationCode, 3, TimeUnit.MINUTES);

        return Response.success();



    }
}
