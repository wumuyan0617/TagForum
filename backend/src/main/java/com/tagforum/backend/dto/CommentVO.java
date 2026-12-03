package com.tagforum.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 一级楼层的响应体，楼中楼嵌在 {@code replies} 里。
 * 结构见 docs/api-design.md 模块④。
 */
public record CommentVO(
        Long id,
        Long postId,
        String content,
        AuthorVO author,
        long likeCount,
        boolean liked,
        LocalDateTime createdAt,
        List<ReplyVO> replies
) {
}
