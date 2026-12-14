package com.tagforum.backend.controller;

import com.tagforum.backend.common.ApiResponse;
import com.tagforum.backend.dto.PageVO;
import com.tagforum.backend.dto.PostListItemVO;
import com.tagforum.backend.dto.SectionVO;
import com.tagforum.backend.service.PostQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/sections")
public class SectionController {

    private final PostQueryService postQueries;

    public SectionController(PostQueryService postQueries) {
        this.postQueries = postQueries;
    }

    @GetMapping
    public ApiResponse<List<SectionVO>> list() {
        return ApiResponse.ok(postQueries.listSections());
    }

    @GetMapping("/{id}/posts")
    public ApiResponse<PageVO<PostListItemVO>> posts(@PathVariable Long id,
                                                     @RequestParam(defaultValue = "new") String sort,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(postQueries.listBySection(id, sort, page, size));
    }
}
