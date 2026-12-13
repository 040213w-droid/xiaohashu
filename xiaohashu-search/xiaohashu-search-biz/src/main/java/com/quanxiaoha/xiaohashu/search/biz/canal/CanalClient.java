package com.quanxiaoha.xiaohashu.search.biz.canal;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.client.CanalConnectors;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.Objects;

/**
 * Canal 客户端，对应教程第 22.2 节。
 */
@Component
@Slf4j
public class CanalClient implements DisposableBean {

    @Resource
    private CanalProperties canalProperties;

    private CanalConnector canalConnector;

    /**
     * 实例化 Canal 连接对象并订阅指定数据库表。
     *
     * @return Canal 连接对象
     */
    @Bean
    public CanalConnector getCanalConnector() {
        // Canal 连接地址
        String address = canalProperties.getAddress();
        String[] addressArr = address.split(":");
        // IP 地址
        String host = addressArr[0];
        // 端口
        int port = Integer.parseInt(addressArr[1]);

        // 创建一个 CanalConnector 实例，连接到指定的 Canal 服务端
        canalConnector = CanalConnectors.newSingleConnector(
                new InetSocketAddress(host, port),
                canalProperties.getDestination(),
                canalProperties.getUsername(),
                canalProperties.getPassword());

        // 连接服务端、订阅表，并回到上次提交的消费位点
        canalConnector.connect();
        canalConnector.subscribe(canalProperties.getSubscribe());
        canalConnector.rollback();
        return canalConnector;
    }

    /** Spring 容器销毁时释放 Canal 长连接。 */
    @Override
    public void destroy() {
        if (Objects.nonNull(canalConnector)) {
            canalConnector.disconnect();
        }
    }
}
