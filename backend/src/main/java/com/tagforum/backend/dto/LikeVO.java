package com.tagforum.backend.dto;

/** 点赞接口返回：当前用户是否已赞 + 最新点赞数。B 用它做按钮状态。 */
public record LikeVO(boolean liked, long likeCount) {
}
