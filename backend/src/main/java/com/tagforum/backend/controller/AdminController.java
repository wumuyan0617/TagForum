package com.tagforum.backend.controller;

import com.tagforum.backend.common.ApiResponse;
import com.tagforum.backend.common.annotation.RequireAdmin;
import com.tagforum.backend.dto.AdminCommentVO;
import com.tagforum.backend.dto.AdminUserVO;
import com.tagforum.backend.dto.MuteReq;
import com.tagforum.backend.dto.PageVO;
import com.tagforum.backend.dto.SectionReq;
import com.tagforum.backend.dto.SectionVO;
import com.tagforum.backend.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模块⑤：管理端。整个类都要求管理员角色（{@code @RequireAdmin}），
 * 非管理员访问统一返回 40301。
 */
@RestController
@RequestMapping("/admin")
@RequireAdmin
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    // ---------- 分区管理 ----------

    @PostMapping("/sections")
    public ApiResponse<SectionVO> createSection(@Valid @RequestBody SectionReq req) {
        return ApiResponse.ok(adminService.createSection(req));
    }

    @PutMapping("/sections/{id}")
    public ApiResponse<SectionVO> updateSection(@PathVariable Long id,
                                                @Valid @RequestBody SectionReq req) {
        return ApiResponse.ok(adminService.updateSection(id, req));
    }

    /** 分区下还有帖子时拒绝删除（设计决策 D5）。 */
    @DeleteMapping("/sections/{id}")
    public ApiResponse<Void> deleteSection(@PathVariable Long id) {
        adminService.deleteSection(id);
        return ApiResponse.ok();
    }

    // ---------- 内容管理 ----------

    /** 删除违规帖（任意作者），级联清理评论/点赞/标签关联。 */
    @DeleteMapping("/posts/{id}")
    public ApiResponse<Void> deletePost(@PathVariable Long id) {
        adminService.deletePost(id);
        return ApiResponse.ok();
    }

    /** 删除违规评论（任意作者）。 */
    @DeleteMapping("/comments/{id}")
    public ApiResponse<Void> deleteComment(@PathVariable Long id) {
        adminService.deleteComment(id);
        return ApiResponse.ok();
    }

    /** 违规评论审核列表（原 api-design 漏定义，按 B 的管理页需求补齐）。 */
    @GetMapping("/comments")
    public ApiResponse<PageVO<AdminCommentVO>> comments(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.listComments(keyword, page, size));
    }

    // ---------- 用户管理 ----------

    /** 禁言 / 解禁。hours 省略 = 永久禁言。 */
    @PostMapping("/users/{id}/mute")
    public ApiResponse<AdminUserVO> mute(@PathVariable Long id,
                                         @Valid @RequestBody MuteReq req) {
        return ApiResponse.ok(adminService.muteUser(id, req));
    }

    @GetMapping("/users")
    public ApiResponse<PageVO<AdminUserVO>> users(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.listUsers(keyword, page, size));
    }
}
