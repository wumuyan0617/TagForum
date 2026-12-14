package com.tagforum.backend.controller;

import com.tagforum.backend.common.ApiResponse;
import com.tagforum.backend.dto.PageVO;
import com.tagforum.backend.dto.PostListItemVO;
import com.tagforum.backend.dto.TagVO;
import com.tagforum.backend.service.PostQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class SearchController {

    private final PostQueryService postQueries;

    public SearchController(PostQueryService postQueries) {
        this.postQueries = postQueries;
    }

    @GetMapping("/tags/hot")
    public ApiResponse<List<TagVO>> hotTags() {
        return ApiResponse.ok(postQueries.hotTags());
    }

    /** 标签候选搜索（契约缺口3）：GET /api/tags?keyword=。 */
    @GetMapping("/tags")
    public ApiResponse<List<TagVO>> tags(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(postQueries.searchTags(keyword));
    }

    @GetMapping("/tags/{id}/posts")
    public ApiResponse<PageVO<PostListItemVO>> tagPosts(@PathVariable Long id,
                                                        @RequestParam(defaultValue = "new") String sort,
                                                        @RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(postQueries.listByTag(id, sort, page, size));
    }

    @GetMapping("/search")
    public ApiResponse<PageVO<PostListItemVO>> search(@RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) Long tagId,
                                                     @RequestParam(required = false) Long sectionId,
                                                     @RequestParam(defaultValue = "new") String sort,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(postQueries.search(keyword, tagId, sectionId, sort, page, size));
    }
}
