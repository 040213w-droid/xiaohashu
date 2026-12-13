package com.quanxiaoha.xiaohashu.note.biz.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.context.LoginUserContextHolder;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.ChannelDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteLikeDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.TopicDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.DiscoverNoteListReqVO;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.NoteItemRspVO;
import com.quanxiaoha.xiaohashu.note.biz.rpc.CountRpcService;
import com.quanxiaoha.xiaohashu.note.biz.rpc.UserRpcService;
import com.quanxiaoha.xiaohashu.user.dto.resp.FindUserByIdRspDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedServiceImplTest {

    @InjectMocks
    private FeedServiceImpl feedService;
    @Mock
    private ChannelDOMapper channelDOMapper;
    @Mock
    private TopicDOMapper topicDOMapper;
    @Mock
    private NoteDOMapper noteDOMapper;
    @Mock
    private NoteLikeDOMapper noteLikeDOMapper;
    @Mock
    private UserRpcService userRpcService;
    @Mock
    private CountRpcService countRpcService;

    @AfterEach
    void clearLoginContext() {
        LoginUserContextHolder.clear();
    }

    @Test
    void shouldAssembleDiscoverCardWithBatchRpcData() throws Exception {
        NoteDO note = NoteDO.builder()
                .id(1001L).creatorId(4L).type(0).title("联调笔记")
                .imgUris("https://img/cover.png,https://img/second.png")
                .build();
        when(noteDOMapper.selectDiscoverNoteList(2L, 10, 10)).thenReturn(List.of(note));
        when(userRpcService.findByIds(List.of(4L))).thenReturn(List.of(
                FindUserByIdRspDTO.builder().id(4L).nickName("小哈").avatar("avatar.png").build()));
        when(countRpcService.findByNoteIds(List.of(1001L))).thenReturn(List.of(
                FindNoteCountRspDTO.builder().noteId(1001L).likeTotal(12L).build()));

        Response<List<NoteItemRspVO>> response = feedService.findDiscoverNotes(
                DiscoverNoteListReqVO.builder().channelId(2L).pageNo(2).build());

        assertTrue(response.isSuccess());
        assertEquals(1, response.getData().size());
        NoteItemRspVO card = response.getData().get(0);
        assertEquals(1001L, card.getNoteId());
        assertEquals("https://img/cover.png", card.getCover());
        assertEquals("小哈", card.getNickname());
        assertEquals("12", card.getLikeTotal());
        assertFalse(card.getIsLiked());
        verify(noteDOMapper).selectDiscoverNoteList(2L, 10, 10);

        // 序列化名称必须是前端卡片使用的 id，而不是 Java 内部字段名 noteId。
        JsonNode json = new ObjectMapper().valueToTree(card);
        assertEquals(1001L, json.get("id").asLong());
        assertFalse(json.has("noteId"));
    }

    @Test
    void shouldReturnEmptyListWithoutCallingRemoteServices() {
        when(noteDOMapper.selectDiscoverNoteList(null, 0, 10)).thenReturn(List.of());

        Response<List<NoteItemRspVO>> response = feedService.findDiscoverNotes(
                DiscoverNoteListReqVO.builder().pageNo(null).build());

        assertTrue(response.isSuccess());
        assertNotNull(response.getData());
        assertTrue(response.getData().isEmpty());
    }
}
