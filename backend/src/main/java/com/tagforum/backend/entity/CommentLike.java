package com.tagforum.backend.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 点赞表 t_comment_like（联合主键 comment_id + user_id，天然去重）。
 * 取消点赞即删行；点赞数实时 COUNT，不冗余列（量小，够用）。
 */
@TableName("t_comment_like")
public class CommentLike {

    private Long commentId;

    private Long userId;

    private LocalDateTime createdAt;

    public Long getCommentId() {
        return commentId;
    }

    public void setCommentId(Long commentId) {
        this.commentId = commentId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
