package org.jiangsu.xiaohashu.auth;

import com.alibaba.druid.filter.config.ConfigTools;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DruidTests {


    /**
     * Druid 密码加密
     */
    @Test
    @SneakyThrows
    void testEncodePassword() {
        // 测试只使用虚拟字符串，禁止把真实数据库密码或生成的密钥输出到构建日志。
        String password = "local-test-password";
        String[] arr = ConfigTools.genKeyPair(512);

        String encodePassword = ConfigTools.encrypt(arr[0], password);
        String decodedPassword = ConfigTools.decrypt(arr[1], encodePassword);

        // 只验证加解密结果，不打印私钥、公钥和密文。
        assertEquals(password, decodedPassword);
    }

}
