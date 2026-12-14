package com.tagforum.backend.controller;

import com.tagforum.backend.common.ApiResponse;
import com.tagforum.backend.common.annotation.RequireLogin;
import com.tagforum.backend.common.annotation.RequireNotMuted;
import com.tagforum.backend.dto.CreatePostReq;
import com.tagforum.backend.dto.PostDetailVO;
import com.tagforum.backend.dto.UpdatePostReq;
import com.tagforum.backend.service.PostQueryService;
import com.tagforum.backend.service.PostService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/posts")
public class PostController {

    private final PostService postService;
    private final PostQueryService postQueries;

    public PostController(PostService postService, PostQueryService postQueries) {
        this.postService = postService;
        this.postQueries = postQueries;
    }

    @PostMapping
    @RequireLogin
    @RequireNotMuted
    public ApiResponse<PostDetailVO> create(@Valid @RequestBody CreatePostReq req) {
        return ApiResponse.ok(postService.create(req));
    }

    @GetMapping("/{id}")
    public ApiResponse<PostDetailVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(postQueries.readPost(id));
    }

    @PutMapping("/{id}")
    @RequireLogin
    @RequireNotMuted
    public ApiResponse<PostDetailVO> update(@PathVariable Long id, @Valid @RequestBody UpdatePostReq req) {
        return ApiResponse.ok(postService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @RequireLogin
    public ApiResponse<Void> delete(@PathVariable Long id) {
        postService.delete(id);
        return ApiResponse.ok();
    }
}
