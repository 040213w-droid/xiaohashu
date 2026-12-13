package com.quanxiaoha.xiaohashu.oss.api;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.oss.api.config.FormFeignConfig;
import com.quanxiaoha.xiaohashu.oss.constant.ApiConstants;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

/**
 * @author: 犬小哈
 * @date: 2024/4/13 22:56
 * @version: v1.0.0
 * @description: TODO
 **/
@FeignClient(name = ApiConstants.SERVICE_NAME, configuration = FormFeignConfig.class)
public interface FileFeignApi {

    String PREFIX = "/file";

    /**
     * Feign 测试接口。
     */
    @PostMapping(value = PREFIX + "/test")
    Response<?> test();

    /**
     * 以 multipart/form-data 形式上传文件。
     *
     * @param file 待上传文件
     * @return 文件访问地址
     */
    @PostMapping(value = PREFIX + "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Response<String> uploadFile(@RequestPart("file") MultipartFile file);

}

