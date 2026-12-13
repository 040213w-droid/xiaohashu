package com.quanxiaoha.xiaohashu.comment.biz.service;

import com.quanxiaoha.framework.common.response.Response;
import com.quanxiaoha.framework.common.response.PageResponse;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindCommentItemRspVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindCommentPageListReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.LikeUnlikeCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.DeleteCommentReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.FindChildCommentPageListReqVO;
import com.quanxiaoha.xiaohashu.comment.biz.model.vo.PublishCommentReqVO;

/**
 * @author: 犬小哈
 * @date: 2024/4/7 15:41
 * @version: v1.0.0
 * @description: 评论业务
 **/
public interface CommentService {

    /**
     * 发布评论
     * @param publishCommentReqVO
     * @return
     */
    Response<?> publishComment(PublishCommentReqVO publishCommentReqVO);

    /** 查询一级评论分页及每条评论的首条回复。 */
    PageResponse<FindCommentItemRspVO> findCommentPageList(FindCommentPageListReqVO reqVO);

    /**
     *
     * 点赞
     * @param reqVO
     * @return
     */
    Response<?> likeComment(LikeUnlikeCommentReqVO reqVO);

    /**
     * 取消点赞
     * @param reqVO
     * @return
     */
    Response<?> unlikeComment(LikeUnlikeCommentReqVO reqVO);

    /**
     * 删除评论
     * @param reqVO
     * @return
     */
    Response<?> deleteComment(DeleteCommentReqVO reqVO);

    /** 删除当前评论服务实例中的 Caffeine 评论详情缓存。 */
    void deleteCommentLocalCache(Long commentId);



    PageResponse<FindCommentItemRspVO> findChildCommentPageList(FindChildCommentPageListReqVO reqVO);
}
