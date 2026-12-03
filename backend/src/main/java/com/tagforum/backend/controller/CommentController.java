package com.tagforum.backend.controller;

import com.tagforum.backend.common.ApiResponse;
import com.tagforum.backend.common.annotation.RequireLogin;
import com.tagforum.backend.common.annotation.RequireNotMuted;
import com.tagforum.backend.dto.CommentCreateReq;
import com.tagforum.backend.dto.CommentVO;
import com.tagforum.backend.dto.LikeVO;
import com.tagforum.backend.dto.PageVO;
import com.tagforum.backend.dto.ReplyCreateReq;
import com.tagforum.backend.dto.ReplyVO;
import com.tagforum.backend.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模块④：评论、楼中楼与点赞。
 *
 * <p>列表接口不要求登录（游客可看），但登录后会额外返回 {@code liked} 标记。
 */
@RestController
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /**
     * 楼层列表：一级楼层分页返回，楼中楼嵌在 replies 里。
     * 返回结构与 B 的 PageResult 一致：{@code {list, total, page, size}}。
     */
    @GetMapping("/posts/{postId}/comments")
    public ApiResponse<PageVO<CommentVO>> list(@PathVariable Long postId,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(commentService.listByPost(postId, page, size));
    }

    /** 发表一级楼层。 */
    @PostMapping("/posts/{postId}/comments")
    @RequireLogin
    @RequireNotMuted
    public ApiResponse<CommentVO> create(@PathVariable Long postId,
                                         @Valid @RequestBody CommentCreateReq req) {
        return ApiResponse.ok(commentService.create(postId, req.content()));
    }

    /**
     * 回复某条评论 → 楼中楼。
     * 路径上的 id 表示"在哪条楼层下回复"，body 里的 replyToCommentId（可选）表示具体回复谁。
     */
    @PostMapping("/comments/{commentId}/replies")
    @RequireLogin
    @RequireNotMuted
    public ApiResponse<ReplyVO> reply(@PathVariable Long commentId,
                                      @Valid @RequestBody ReplyCreateReq req) {
        return ApiResponse.ok(commentService.reply(commentId, req.content(), req.replyToCommentId()));
    }

    /** 删除自己的评论（管理员删违规评论走 /api/admin/comments/{id}）。 */
    @DeleteMapping("/comments/{commentId}")
    @RequireLogin
    public ApiResponse<Void> delete(@PathVariable Long commentId) {
        commentService.delete(commentId);
        return ApiResponse.ok();
    }

    /** 点赞 / 取消点赞。 */
    @PostMapping("/comments/{commentId}/like")
    @RequireLogin
    public ApiResponse<LikeVO> like(@PathVariable Long commentId) {
        return ApiResponse.ok(commentService.toggleLike(commentId));
    }
}
