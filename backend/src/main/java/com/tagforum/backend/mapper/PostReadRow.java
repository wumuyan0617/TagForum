package com.tagforum.backend.mapper;

import java.time.LocalDateTime;

/** 列表和详情查询的投影，只有详情会读取正文和编辑时间。 */
public record PostReadRow(Long id, String title, Long userId, String nickname, Long sectionId,
                          String sectionName, int commentCount, int viewCount, LocalDateTime createdAt,
                          String content, LocalDateTime updatedAt) {
}
