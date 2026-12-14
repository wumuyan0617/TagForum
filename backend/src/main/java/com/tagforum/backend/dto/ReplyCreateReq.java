package com.tagforum.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 回复评论（楼中楼）的请求体。
 *
 * <p>路径上的 {@code commentId} 表示"在哪条楼层下回复"；
 * {@code replyToCommentId} 可选，表示楼中楼里二次回复的具体对象（B 的前端会传）。
 * 都不传就回复楼层主。
 */
public record ReplyCreateReq(

        @NotBlank(message = "回复内容不能为空")
        @Size(max = 1000, message = "回复最长 1000 个字符")
        String content,

        Long replyToCommentId
) {
}
