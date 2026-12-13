package com.quanxiaoha.xiaohashu.note.biz.Controller;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.TopicItemRspVO;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.TopicListReqVO;
import com.quanxiaoha.xiaohashu.note.biz.service.FeedService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 发布笔记时的话题搜索接口。 */
@RestController
@RequestMapping("/topic")
public class TopicController {
    @Resource
    private FeedService feedService;

    @PostMapping("/list")
    public Response<List<TopicItemRspVO>> findTopics(@RequestBody TopicListReqVO requestVO) {
        return feedService.findTopics(requestVO);
    }
}
