package com.tagforum.backend;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 模块①：注册 / 登录 / 当前用户 / 修改资料。 */
class AuthFlowTest extends ApiTestSupport {

    @Test
    @DisplayName("注册 → 登录 → 取当前用户 → 改昵称")
    void fullAuthFlow() throws Exception {
        MvcResult register = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "alice", "password", PASSWORD, "nickname", "小A"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode registered = body(register);
        assertThat(registered.path("code").asInt()).isZero();
        assertThat(registered.path("data").path("username").asText()).isEqualTo("alice");
        assertThat(registered.path("data").path("role").asText()).isEqualTo("USER");

        String token = login("alice", PASSWORD);
        assertThat(token).isNotBlank();

        MvcResult me = mockMvc.perform(get("/users/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(me).path("data").path("nickname").asText()).isEqualTo("小A");
        // 前端 UserInfo 依赖这两个字段做禁言提示
        assertThat(body(me).path("data").path("muted").asBoolean()).isFalse();
        assertThat(body(me).path("data").path("muteUntil").isNull()).isTrue();

        MvcResult updated = mockMvc.perform(put("/users/me")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "新昵称"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(updated).path("data").path("nickname").asText()).isEqualTo("新昵称");
    }

    @Test
    @DisplayName("重复用户名注册返回 40001")
    void duplicateUsername() throws Exception {
        newUser("bob", "USER");
        MvcResult result = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "bob", "password", PASSWORD, "nickname", "小B"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40001);
    }

    @Test
    @DisplayName("密码错误登录返回 40001")
    void wrongPassword() throws Exception {
        newUser("carol", "USER");
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "carol", "password", "wrong-password"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40001);
    }

    @Test
    @DisplayName("未登录访问 /users/me 返回 40101")
    void meWithoutToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/users/me"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40101);
    }

    @Test
    @DisplayName("改密码时原密码错误返回 40001")
    void changePasswordWithWrongOld() throws Exception {
        newUser("dave", "USER");
        String token = login("dave", PASSWORD);
        MvcResult result = mockMvc.perform(put("/users/me")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("oldPassword", "not-my-password", "newPassword", "654321"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40001);
    }

    @Test
    @DisplayName("参数校验：密码太短返回 40001")
    void shortPassword() throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "erin", "password", "123", "nickname", "小E"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40001);
    }
}
