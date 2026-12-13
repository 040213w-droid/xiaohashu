package com.quanxiaoha.xiaohashu.kv.biz;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// API 模块中的全局异常处理器也属于 KV 服务的运行组件，需一并扫描。
@SpringBootApplication(scanBasePackages = "com.quanxiaoha.xiaohashu.kv")
public class XiaohashuKVBizApplication {

    public static void main(String[] args) {
        SpringApplication.run(XiaohashuKVBizApplication.class, args);
    }

}

