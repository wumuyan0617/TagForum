package com.tagforum.backend.dto;

import com.tagforum.backend.entity.Section;

/**
 * 分区响应体。{@code postCount} 实时统计（设计决策 D2：不冗余列），
 * 管理端新建分区时恒为 0，C 的 GET /api/sections 直接复用本结构。
 */
public record SectionVO(Long id, String name, String description, Integer sortOrder, long postCount) {

    public static SectionVO of(Section section, long postCount) {
        return new SectionVO(section.getId(), section.getName(), section.getDescription(),
                section.getSortOrder(), postCount);
    }
}
