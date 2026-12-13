package com.quanxiaoha.xiaohashu.note.biz.Controller;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.DiscoverNoteListReqVO;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.NoteItemRspVO;
import com.quanxiaoha.xiaohashu.note.biz.service.FeedService;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 发现页公开笔记流。 */
@RestController
@RequestMapping("/discover")
public class DiscoverController {
    @Resource
    private FeedService feedService;

    @PostMapping("/note/list")
    public Response<List<NoteItemRspVO>> findNotes(
            @Validated @RequestBody DiscoverNoteListReqVO requestVO) {
        return feedService.findDiscoverNotes(requestVO);
    }
}
