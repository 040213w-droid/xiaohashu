package com.quanxiaoha.xiaohashu.note.biz.Controller;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.NoteItemRspVO;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.ProfileNoteListReqVO;
import com.quanxiaoha.xiaohashu.note.biz.service.FeedService;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 兼容前端个人主页发布、收藏、点赞三个 Tab 的列表接口。 */
@RestController
@RequestMapping("/profile")
public class ProfileNoteController {
    @Resource
    private FeedService feedService;

    @PostMapping("/note/list")
    public Response<List<NoteItemRspVO>> findProfileNotes(
            @Validated @RequestBody ProfileNoteListReqVO requestVO) {
        return feedService.findProfileNotes(requestVO);
    }
}
