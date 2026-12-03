package com.tagforum.backend.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.tagforum.backend.common.AccountConst;

import java.time.LocalDateTime;

/**
 * 用户表 t_user。
 *
 * <p>禁言语义（设计决策 D3）：{@code status=MUTED} 且
 * （{@code mute_until} 为 NULL 表示永久，或未到期）才算处于禁言期。
 * 到期不做定时任务，读取时惰性判断即可，见 {@link #isMutedNow()}。
 */
@TableName("t_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** BCrypt 哈希，禁止明文；序列化时必须忽略。 */
    @JsonIgnore
    private String passwordHash;

    private String nickname;

    /** USER / ADMIN，取值见 {@link AccountConst}。 */
    private String role;

    /** NORMAL / MUTED。 */
    private String status;

    /** 禁言截止时间；NULL 配合 MUTED 表示永久禁言。 */
    private LocalDateTime muteUntil;

    private LocalDateTime createdAt;

    /** 当前是否真的处于禁言期（到期后自动视为未禁言，无需定时任务）。 */
    public boolean isMutedNow() {
        if (!AccountConst.STATUS_MUTED.equals(status)) {
            return false;
        }
        return muteUntil == null || muteUntil.isAfter(LocalDateTime.now());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getMuteUntil() {
        return muteUntil;
    }

    public void setMuteUntil(LocalDateTime muteUntil) {
        this.muteUntil = muteUntil;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
