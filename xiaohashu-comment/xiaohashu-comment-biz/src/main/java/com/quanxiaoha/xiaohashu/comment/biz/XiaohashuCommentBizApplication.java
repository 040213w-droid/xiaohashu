package com.quanxiaoha.xiaohashu.comment.biz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.retry.annotation.EnableRetry;

@EnableRetry  // 启用 Spring Retry
@SpringBootApplication
@MapperScan("com.quanxiaoha.xiaohashu.comment.biz.domain.mapper")
@EnableFeignClients(basePackages = {"com.quanxiaoha.xiaohashu", "com.quanxiaoha.api"})
public class XiaohashuCommentBizApplication {

    public static void main(String[] args) {
        SpringApplication.run(XiaohashuCommentBizApplication.class, args);
    }

}


