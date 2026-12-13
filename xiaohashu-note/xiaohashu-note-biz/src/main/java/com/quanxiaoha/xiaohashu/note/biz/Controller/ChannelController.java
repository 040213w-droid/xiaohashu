package com.quanxiaoha.xiaohashu.note.biz.Controller;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.ChannelItemRspVO;
import com.quanxiaoha.xiaohashu.note.biz.service.FeedService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 发现页频道接口。 */
@RestController
@RequestMapping("/channel")
public class ChannelController {
    @Resource
    private FeedService feedService;

    @PostMapping("/list")
    public Response<List<ChannelItemRspVO>> findChannels() {
        return feedService.findChannels();
    }
}
