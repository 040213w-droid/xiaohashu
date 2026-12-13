package com.quanxiaoha.xiaohashu.kv.biz.service.impl;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.kv.biz.domain.dataobject.CommentContentDO;
import com.quanxiaoha.xiaohashu.kv.biz.domain.dataobject.CommentContentPrimaryKey;
import com.quanxiaoha.xiaohashu.kv.biz.domain.repository.CommentContentRepository;
import com.quanxiaoha.xiaohashu.kv.biz.service.CommentContentService;
import com.quanxiaoha.xiaohashu.kv.dto.req.BatchAddCommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.req.BatchFindCommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.req.CommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.req.DeleteCommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.rsp.FindCommentContentRspDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.cassandra.core.CassandraTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * @author: 犬小哈
 * @date: 2024/4/7 15:41
 * @version: v1.0.0
 * @description: 评论内容业务
 **/
@Service
@Slf4j
public class CommentContentServiceImpl implements CommentContentService {

    @Resource
    private CassandraTemplate cassandraTemplate;

    @Resource
    private CommentContentRepository commentContentRepository;

    /**
     * 批量添加评论内容
     *
     * @param batchAddCommentContentReqDTO
     * @return
     */
    @Override
    public Response<?> batchAddCommentContent(BatchAddCommentContentReqDTO batchAddCommentContentReqDTO) {
        List<CommentContentReqDTO> comments = batchAddCommentContentReqDTO.getComments();

        // DTO 转 DO
        List<CommentContentDO> contentDOS = comments.stream()
                .map(commentContentReqDTO -> {
                    // 构建主键类
                    CommentContentPrimaryKey commentContentPrimaryKey = CommentContentPrimaryKey.builder()
                            .noteId(commentContentReqDTO.getNoteId())
                            .yearMonth(commentContentReqDTO.getYearMonth())
                            .contentId(UUID.fromString(commentContentReqDTO.getContentId()))
                            .build();

                    // DO 实体类
                    CommentContentDO commentContentDO = CommentContentDO.builder()
                            .primaryKey(commentContentPrimaryKey)
                            .content(commentContentReqDTO.getContent())
                            .build();

                    return commentContentDO;
                }).toList();

        // 批量插入
        cassandraTemplate.batchOps()
                .insert(contentDOS)
                .execute();

        return Response.success();
    }

    /**
     * 批量查询评论正文。
     *
     * @param request
     */
    @Override
    public Response<?> batchFindCommentContent(BatchFindCommentContentReqDTO request) {
        // noteId + yearMonth 是 Cassandra 分区键，因此先按年月分组，
        // 每个分区只发起一次 IN 查询，既遵守 Cassandra 查询规则，也避免逐条查询。
        Map<String, List<UUID>> contentIdsByYearMonth = request.getCommentContentKeys().stream()
                .collect(Collectors.groupingBy(
                        key -> key.getYearMonth(),
                        Collectors.mapping(key -> UUID.fromString(key.getContentId()), Collectors.toList())));

        List<FindCommentContentRspDTO> contents = contentIdsByYearMonth.entrySet().stream()
                .flatMap(entry -> commentContentRepository
                        .findByPrimaryKeyNoteIdAndPrimaryKeyYearMonthAndPrimaryKeyContentIdIn(
                                request.getNoteId(), entry.getKey(), entry.getValue())
                        .stream())
                .map(comment -> FindCommentContentRspDTO.builder()
                        .contentId(comment.getPrimaryKey().getContentId().toString())
                        .content(comment.getContent())
                        .build())
                .toList();
        return Response.success(contents);
    }

    /** 按完整主键删除评论正文；删除不存在的数据也按幂等成功处理。 */
    @Override
    public Response<?> deleteCommentContent(DeleteCommentContentReqDTO request) {
        CommentContentPrimaryKey primaryKey = CommentContentPrimaryKey.builder()
                .noteId(request.getNoteId())
                .yearMonth(request.getYearMonth())
                .contentId(UUID.fromString(request.getContentId()))
                .build();
        commentContentRepository.deleteById(primaryKey);
        return Response.success();
    }
}
