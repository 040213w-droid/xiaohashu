package com.quanxiaoha.xiaohashu.comment.biz.rpc;

import com.google.common.collect.Lists;
import com.quanxiaoha.framework.common.constant.DateConstants;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.xiaohashu.comment.biz.model.bo.CommentBO;
import com.quanxiaoha.xiaohashu.kv.api.KeyValueFeignApi;
import com.quanxiaoha.xiaohashu.kv.dto.req.BatchAddCommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.req.BatchFindCommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.req.FindCommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.rsp.FindCommentContentRspDTO;
import com.quanxiaoha.xiaohashu.kv.dto.req.CommentContentReqDTO;
import com.quanxiaoha.xiaohashu.kv.dto.req.DeleteCommentContentReqDTO;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @author: 犬小哈
 * @date: 2024/4/13 23:29
 * @version: v1.0.0
 * @description: KV 键值服务
 **/
@Component
public class KeyValueRpcService {
    @Resource
    private KeyValueFeignApi keyValueFeignApi;

    /**
     * 批量存储评论内容
     *
     * @param commentBOS 评论业务对象集合
     * @return 是否保存成功
     */
    public boolean batchSaveCommentContent(List<CommentBO> commentBOS) {
        List<CommentContentReqDTO> comments = Lists.newArrayList();

        // BO 转 DTO
        commentBOS.forEach(commentBO -> {
            CommentContentReqDTO commentContentReqDTO = CommentContentReqDTO.builder()
                    .noteId(commentBO.getNoteId())
                    .content(commentBO.getContent())
                    .contentId(commentBO.getContentUuid())
                    .yearMonth(commentBO.getCreateTime().format(DateConstants.DATE_FORMAT_Y_M))
                    .build();
            comments.add(commentContentReqDTO);
        });

        // 构建接口入参实体类
        BatchAddCommentContentReqDTO batchAddCommentContentReqDTO = BatchAddCommentContentReqDTO.builder()
                .comments(comments)
                .build();

        // 调用 KV 存储服务
        Response<?> response = keyValueFeignApi.batchAddCommentContent(batchAddCommentContentReqDTO);

        // 若返参中的 success 为 false，则主动抛出异常，以便调用层回滚事务
        if (!response.isSuccess()) {
            throw new RuntimeException("批量保存评论内容失败");
        }
        return true;
    }

    /** 删除评论正文，失败时抛异常让上层消息重试。 */
    public void deleteCommentContent(CommentBO comment) {
        if (comment == null || Boolean.TRUE.equals(comment.getIsContentEmpty()) || comment.getContentUuid() == null) return;
        DeleteCommentContentReqDTO request = new DeleteCommentContentReqDTO();
        request.setNoteId(comment.getNoteId());
        request.setContentId(comment.getContentUuid());
        request.setYearMonth(comment.getCreateTime().format(DateConstants.DATE_FORMAT_Y_M));
        Response<?> response = keyValueFeignApi.deleteCommentContent(request);
        if (response == null || !response.isSuccess()) throw new IllegalStateException("删除评论正文失败");
    }

    /** 批量获取评论正文，避免评论列表逐条调用 KV 服务。 */
    public List<FindCommentContentRspDTO> batchFindCommentContent(
            Long noteId, List<FindCommentContentReqDTO> keys) {
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        Response<List<FindCommentContentRspDTO>> response = keyValueFeignApi.batchFindCommentContent(
                BatchFindCommentContentReqDTO.builder()
                        .noteId(noteId).commentContentKeys(keys).build());
        if (!response.isSuccess() || response.getData() == null) {
            return List.of();
        }
        return response.getData();
    }
}
