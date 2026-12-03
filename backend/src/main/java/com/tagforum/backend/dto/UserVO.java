package com.tagforum.backend.dto;

import com.tagforum.backend.entity.User;

import java.time.LocalDateTime;

/**
 * 对外暴露的用户信息。**绝不包含 passwordHash**。
 *
 * <p>B 的前端用它判断 role 决定是否显示管理入口，并用 {@code muted/muteUntil} 做禁言提示，
 * 字段需与 frontend/src/api/types.ts 的 UserInfo 保持一致。
 */
public record UserVO(Long id, String username, String nickname, String role,
                     boolean muted, LocalDateTime muteUntil) {

    public static UserVO of(User user) {
        if (user == null) {
            return null;
        }
        return new UserVO(user.getId(), user.getUsername(), user.getNickname(), user.getRole(),
                user.isMutedNow(), user.getMuteUntil());
    }

    /** 评论作者等只需要 id + 昵称的场景。 */
    public AuthorVO toAuthor() {
        return new AuthorVO(id, nickname);
    }
}
