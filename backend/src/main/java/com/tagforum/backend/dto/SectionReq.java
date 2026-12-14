package com.tagforum.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 新建/编辑分区的请求体（POST|PUT /api/admin/sections）。 */
public record SectionReq(

        @NotBlank(message = "分区名不能为空")
        @Size(max = 32, message = "分区名最长 32 个字符")
        String name,

        @Size(max = 200, message = "分区简介最长 200 个字符")
        String description,

        Integer sortOrder
) {
}
