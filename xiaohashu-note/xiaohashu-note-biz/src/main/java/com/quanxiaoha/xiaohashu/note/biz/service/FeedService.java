package com.quanxiaoha.xiaohashu.note.biz.service;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.*;

import java.util.List;

/** 负责发现页、频道、话题和个人主页列表等读接口。 */
public interface FeedService {
    Response<List<ChannelItemRspVO>> findChannels();

    Response<List<NoteItemRspVO>> findDiscoverNotes(DiscoverNoteListReqVO requestVO);

    Response<List<TopicItemRspVO>> findTopics(TopicListReqVO requestVO);

    Response<List<NoteItemRspVO>> findProfileNotes(ProfileNoteListReqVO requestVO);
}
