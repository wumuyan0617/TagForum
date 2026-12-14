package com.tagforum.backend.dto;

import com.tagforum.backend.entity.User;

import java.time.LocalDateTime;

/** 管理端用户列表项（GET /api/admin/users）。 */
public record AdminUserVO(
        Long id,
        String username,
        String nickname,
        String role,
        boolean muted,
        LocalDateTime muteUntil,
        LocalDateTime createdAt
) {

    public static AdminUserVO of(User user) {
        return new AdminUserVO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getRole(),
                user.isMutedNow(),
                user.getMuteUntil(),
                user.getCreatedAt());
    }
}
