package com.quanxiaoha.xiaohashu.comment.biz.controller;

import com.quanxiaoha.framework.biz.operationlog.aspect.ApiOperationLog;
import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.common.response.PageResponse;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindCommentItemRspVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindCommentPageListReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.LikeUnlikeCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.DeleteCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindChildCommentPageListReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.PublishCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.service.CommentService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author: 犬小哈
 * @date: 2024/4/4 13:22
 * @version: v1.0.0
 * @description: 评论
 **/
@RestController
@RequestMapping("/comment")
@Slf4j
public class CommentController {

    @Resource
    private CommentService commentService;

    @PostMapping("/publish")
    @ApiOperationLog(description = "发布评论")
    public Response<?> publishComment(@Validated @RequestBody PublishCommentReqVO publishCommentReqVO) {
        return commentService.publishComment(publishCommentReqVO);
    }

    /** 评论列表接口：固定每页 10 条一级评论。 */
    @PostMapping("/list")
    @ApiOperationLog(description = "查询评论列表")
    public PageResponse<FindCommentItemRspVO> findCommentPageList(
            @Validated @RequestBody FindCommentPageListReqVO reqVO) {
        return commentService.findCommentPageList(reqVO);
    }

    @PostMapping("/like")
    @ApiOperationLog(description = "点赞评论")
    public Response<?> likeComment(@Validated @RequestBody LikeUnlikeCommentReqVO reqVO) {
        return commentService.likeComment(reqVO);
    }

    @PostMapping("/unlike")
    @ApiOperationLog(description = "取消点赞评论")
    public Response<?> unlikeComment(@Validated @RequestBody LikeUnlikeCommentReqVO reqVO) {
        return commentService.unlikeComment(reqVO);
    }

    @PostMapping("/delete")
    @ApiOperationLog(description = "删除评论")
    public Response<?> deleteComment(@Validated @RequestBody DeleteCommentReqVO reqVO) {
        return commentService.deleteComment(reqVO);
    }

    @PostMapping("/child/list")
    @ApiOperationLog(description = "查询子评论列表")
    public PageResponse<FindCommentItemRspVO> findChildCommentPageList(@Validated @RequestBody FindChildCommentPageListReqVO reqVO) {
        return commentService.findChildCommentPageList(reqVO);
    }

}


