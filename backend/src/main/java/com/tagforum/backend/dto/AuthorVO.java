package com.tagforum.backend.dto;

/**
 * 评论/帖子作者的精简信息，对应 api-design 里的 {@code author: {id, nickname}}。
 */
public record AuthorVO(Long id, String nickname) {
}
