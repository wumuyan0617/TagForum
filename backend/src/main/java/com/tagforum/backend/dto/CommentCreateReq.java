package com.tagforum.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 发表评论/回复的请求体。 */
public record CommentCreateReq(

        @NotBlank(message = "评论内容不能为空")
        @Size(max = 1000, message = "评论最长 1000 个字符")
        String content
) {
}
