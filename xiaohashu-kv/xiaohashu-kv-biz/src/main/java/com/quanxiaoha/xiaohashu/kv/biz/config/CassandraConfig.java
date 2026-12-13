package com.quanxiaoha.xiaohashu.kv.biz.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.cassandra.config.AbstractCassandraConfiguration;
import org.springframework.data.cassandra.config.SchemaAction;

/**
 * @description: Cassandra 配置类
 **/
@Configuration
public class CassandraConfig extends AbstractCassandraConfiguration {

    /**
     * 从 Spring 配置文件中读取 spring.cassandra.port 的值，并注入到 port 变量中。
     */
    @Value("${spring.cassandra.keyspace-name}")
    private String keySpace;

    @Value("${spring.cassandra.contact-points}")
    private String contactPoints;

    @Value("${spring.cassandra.port}")
    private int port;

    @Value("${spring.cassandra.schema-action:NONE}")
    private String schemaAction;

    /*
     * Provide a keyspace name to the configuration.
     */
    @Override
    public String getKeyspaceName() {
        return keySpace;
    }

    @Override
    public String getContactPoints() {
        return contactPoints;
    }

    @Override
    public int getPort() {
        return port;
    }

    /**
     * 指定 Cassandra 实体所在包。
     * 当前配置类位于 config 包中，若不显式指定，自动建表只会扫描 config 包，
     * domain.dataobject 下的评论正文、笔记正文实体就不会参与建表。
     */
    @Override
    public String[] getEntityBasePackages() {
        return new String[]{"com.quanxiaoha.xiaohashu.kv.biz.domain.dataobject"};
    }

    /**
     * 将 application-dev.yml 中的 schema-action 交给自定义 Cassandra 配置。
     * 如果不重写此方法，AbstractCassandraConfiguration 会使用默认 NONE，
     * 导致 comment_content 等实体表不会自动创建。
     */
    @Override
    public SchemaAction getSchemaAction() {
        return SchemaAction.valueOf(schemaAction);
    }
}
