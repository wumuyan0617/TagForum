package com.tagforum.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PostListItemVO(Long id, String title, AuthorVO author, Long sectionId,
                             String sectionName, List<TagVO> tags, int commentCount,
                             int viewCount, LocalDateTime createdAt) {
}
