package com.quanxiaoha.xiaohashu.kv.biz.config;

import org.apache.rocketmq.spring.autoconfigure.RocketMQAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** 显式启用 RocketMQ 消费者自动配置。 */
@Configuration
@Import(RocketMQAutoConfiguration.class)
public class RocketMQConfig {
}
