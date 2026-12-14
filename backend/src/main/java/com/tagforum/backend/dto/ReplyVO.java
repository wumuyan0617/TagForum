package com.tagforum.backend.dto;

import java.time.LocalDateTime;

/**
 * 楼中楼的响应体。
 *
 * <p>{@code replyToNickname} 用于展示"回复 @某某"；为空表示直接回复楼层主。
 */
public record ReplyVO(
        Long id,
        Long postId,
        String content,
        AuthorVO author,
        String replyToNickname,
        LocalDateTime createdAt
) {
}
