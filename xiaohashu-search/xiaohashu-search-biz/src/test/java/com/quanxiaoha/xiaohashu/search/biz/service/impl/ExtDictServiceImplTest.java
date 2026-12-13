package com.quanxiaoha.xiaohashu.search.biz.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证教程第 21.8 节要求的词典正文和热更新响应头。
 */
class ExtDictServiceImplTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldReturnDictionaryWithHotUpdateHeaders() throws Exception {
        Path dictionary = tempDir.resolve("mydict_hot_update.dic");
        Files.writeString(dictionary, "打工人\n打工魂\n社畜\n", StandardCharsets.UTF_8);

        ExtDictServiceImpl service = new ExtDictServiceImpl();
        ReflectionTestUtils.setField(service, "hotUpdateExtDict", dictionary.toString());

        ResponseEntity<String> response = service.getHotUpdateExtDict();

        assertNotNull(response);
        assertEquals("打工人\n打工魂\n社畜", response.getBody());
        assertNotNull(response.getHeaders().getFirst(HttpHeaders.ETAG));
        assertTrue(response.getHeaders().getLastModified() > 0);
        assertEquals(MediaType.valueOf("text/plain;charset=UTF-8"),
                response.getHeaders().getContentType());
    }
}
