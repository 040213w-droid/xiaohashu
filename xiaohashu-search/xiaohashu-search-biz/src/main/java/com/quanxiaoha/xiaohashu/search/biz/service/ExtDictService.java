package com.quanxiaoha.xiaohashu.search.biz.service;

import org.springframework.http.ResponseEntity;

/**
 * @author: 犬小哈
 * @date: 2024/4/7 15:41
 * @version: v1.0.0
 * @description: 拓展词典
 **/
public interface ExtDictService {

    /**
     * 获取热更新词典
     * @return 词典内容以及 IK 热更新所需的响应头
     */
    ResponseEntity<String> getHotUpdateExtDict();
}
