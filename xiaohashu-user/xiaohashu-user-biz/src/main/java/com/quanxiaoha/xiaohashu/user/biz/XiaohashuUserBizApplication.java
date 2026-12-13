package com.quanxiaoha.xiaohashu.user.biz;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.mybatis.spring.annotation.MapperScan;


@EnableFeignClients(basePackages = "com.quanxiaoha")
@MapperScan("com.quanxiaoha.xiaohashu.user.biz.domain.mapper") // 扫描 Mapper 接口
@SpringBootApplication(scanBasePackages = {
        "com.quanxiaoha.xiaohashu.user.biz", "com.quanxiaoha.xiaohashu.count.fallback"})
public class XiaohashuUserBizApplication { // 用户服务启动类

    public static void main(String[] args) {
        SpringApplication.run(XiaohashuUserBizApplication.class, args); // 启动 Spring Boot 用户服务
    }

}
