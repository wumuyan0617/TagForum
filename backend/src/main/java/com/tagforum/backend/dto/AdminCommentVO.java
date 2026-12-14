package com.tagforum.backend.dto;

import java.time.LocalDateTime;

/**
 * 管理端违规评论列表项（GET /api/admin/comments）。
 *
 * <p>字段与 B 的 frontend/src/api/types.ts 中 {@code AdminCommentRow} 对齐：
 * 评论审核页需要"这条评论属于哪个帖子"，所以带上 postTitle。
 */
public record AdminCommentVO(
        Long id,
        Long postId,
        String postTitle,
        String content,
        AuthorVO author,
        LocalDateTime createdAt
) {
}
