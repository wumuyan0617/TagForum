package com.tagforum.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

public record TagVO(Long id, String name, @JsonInclude(JsonInclude.Include.NON_NULL) Long postCount) {
}
