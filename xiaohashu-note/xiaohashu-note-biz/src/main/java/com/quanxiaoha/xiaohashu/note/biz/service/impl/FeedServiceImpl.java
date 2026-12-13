package com.quanxiaoha.xiaohashu.note.biz.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.context.LoginUserContextHolder;
import com.quanxiaoha.xiaohashu.count.dto.resp.FindNoteCountRspDTO;
import com.quanxiaoha.xiaohashu.note.biz.domain.dataobject.NoteDO;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.ChannelDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.NoteLikeDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.domain.mapper.TopicDOMapper;
import com.quanxiaoha.xiaohashu.note.biz.model.vo.*;
import com.quanxiaoha.xiaohashu.note.biz.rpc.CountRpcService;
import com.quanxiaoha.xiaohashu.note.biz.rpc.UserRpcService;
import com.quanxiaoha.xiaohashu.note.biz.service.FeedService;
import com.quanxiaoha.xiaohashu.user.dto.resp.FindUserByIdRspDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 聚合笔记、作者和计数数据，输出前端可以直接渲染的卡片列表。
 *
 * <p>数据库只保存笔记主体；昵称来自用户服务，点赞数来自计数服务，所以这里承担跨服务组装职责。</p>
 */
@Service
public class FeedServiceImpl implements FeedService {
    private static final int PAGE_SIZE = 10;

    @Resource
    private ChannelDOMapper channelDOMapper;
    @Resource
    private TopicDOMapper topicDOMapper;
    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private NoteLikeDOMapper noteLikeDOMapper;
    @Resource
    private UserRpcService userRpcService;
    @Resource
    private CountRpcService countRpcService;

    @Override
    public Response<List<ChannelItemRspVO>> findChannels() {
        List<ChannelItemRspVO> channels = channelDOMapper.selectAllActive().stream()
                .map(channel -> ChannelItemRspVO.builder()
                        .id(channel.getId()).name(channel.getName()).build())
                .toList();
        return Response.success(channels);
    }

    @Override
    public Response<List<NoteItemRspVO>> findDiscoverNotes(DiscoverNoteListReqVO requestVO) {
        int pageNo = normalizePageNo(requestVO.getPageNo());
        List<NoteDO> notes = noteDOMapper.selectDiscoverNoteList(
                requestVO.getChannelId(), (pageNo - 1) * PAGE_SIZE, PAGE_SIZE);
        return Response.success(assembleCards(notes));
    }

    @Override
    public Response<List<TopicItemRspVO>> findTopics(TopicListReqVO requestVO) {
        String keyword = StrUtil.trim(requestVO.getKeyword());
        List<TopicItemRspVO> topics = topicDOMapper.selectActiveByKeyword(keyword).stream()
                .map(topic -> TopicItemRspVO.builder()
                        .id(topic.getId()).name(topic.getName()).noteCount(0L).build())
                .toList();
        return Response.success(topics);
    }

    @Override
    public Response<List<NoteItemRspVO>> findProfileNotes(ProfileNoteListReqVO requestVO) {
        int pageNo = normalizePageNo(requestVO.getPageNo());
        List<NoteDO> notes = noteDOMapper.selectProfileNoteList(
                requestVO.getUserId(), requestVO.getType(), (pageNo - 1) * PAGE_SIZE, PAGE_SIZE);
        return Response.success(assembleCards(notes));
    }

    private int normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    /**
     * 批量组装卡片，避免“每篇笔记分别查询作者和计数”的 N+1 问题。
     */
    private List<NoteItemRspVO> assembleCards(List<NoteDO> noteDOS) {
        if (CollUtil.isEmpty(noteDOS)) {
            return Collections.emptyList();
        }

        List<Long> creatorIds = noteDOS.stream().map(NoteDO::getCreatorId).distinct().toList();
        // 批量 RPC 对已注销作者可能返回 null 占位；先过滤再转 Map，避免 Collectors.toMap 空指针。
        Map<Long, FindUserByIdRspDTO> userMap = userRpcService.findByIds(creatorIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(FindUserByIdRspDTO::getId, Function.identity(), (left, right) -> left));

        List<Long> noteIds = noteDOS.stream().map(NoteDO::getId).toList();
        List<FindNoteCountRspDTO> countList = countRpcService.findByNoteIds(noteIds);
        Map<Long, FindNoteCountRspDTO> countMap = CollUtil.isEmpty(countList)
                ? Collections.emptyMap()
                : countList.stream().filter(Objects::nonNull).collect(Collectors.toMap(
                        FindNoteCountRspDTO::getNoteId, Function.identity(), (left, right) -> left));

        Long currentUserId = LoginUserContextHolder.getUserId();
        Set<Long> likedNoteIds = currentUserId == null
                ? Collections.emptySet()
                : new HashSet<>(noteLikeDOMapper.selectNoteIdsByUserId(currentUserId));

        return noteDOS.stream().map(note -> {
            FindUserByIdRspDTO user = userMap.get(note.getCreatorId());
            FindNoteCountRspDTO count = countMap.get(note.getId());
            String cover = StrUtil.isBlank(note.getImgUris())
                    ? null : StrUtil.split(note.getImgUris(), ',').get(0);

            return NoteItemRspVO.builder()
                    .noteId(note.getId())
                    .type(note.getType())
                    .cover(cover)
                    .videoUri(note.getVideoUri())
                    .title(note.getTitle())
                    .creatorId(note.getCreatorId())
                    .nickname(user == null ? "已注销用户" : user.getNickName())
                    .avatar(user == null ? null : user.getAvatar())
                    .likeTotal(count == null || count.getLikeTotal() == null
                            ? "0" : NumberUtil.decimalFormat("0", count.getLikeTotal()))
                    .isLiked(likedNoteIds.contains(note.getId()))
                    .build();
        }).toList();
    }
}
