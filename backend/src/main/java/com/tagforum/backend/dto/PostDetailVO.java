package com.tagforum.backend.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.time.LocalDateTime;

public record PostDetailVO(@JsonUnwrapped PostListItemVO summary, String content, LocalDateTime updatedAt) {
}
