package com.tagforum.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreatePostReq(
        @NotNull @Positive Long sectionId,
        @NotBlank @Size(max = 100) String title,
        @NotBlank String content,
        List<@NotNull @Positive Long> tagIds,
        List<@NotBlank String> newTags) {
}
