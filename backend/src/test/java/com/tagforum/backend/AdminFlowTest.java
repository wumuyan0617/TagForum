package com.tagforum.backend;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.tagforum.backend.entity.Comment;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.entity.Section;
import com.tagforum.backend.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 模块⑤：分区管理、内容治理、禁言、用户列表。 */
class AdminFlowTest extends ApiTestSupport {

    private User admin;
    private User member;
    private Section section;
    private Post post;
    private String adminToken;
    private String memberToken;

    @BeforeEach
    void setUp() throws Exception {
        admin = newUser("admin", "ADMIN");
        member = newUser("member", "USER");
        section = newSection("游戏");
        post = newPost(section.getId(), member.getId(), "攻略：第一章");
        adminToken = login("admin", PASSWORD);
        memberToken = login("member", PASSWORD);
    }

    @Test
    @DisplayName("普通用户访问管理接口返回 40301")
    void memberCannotEnterAdmin() throws Exception {
        MvcResult result = mockMvc.perform(get("/admin/users")
                        .header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40301);
    }

    @Test
    @DisplayName("分区新建 / 重名拦截 / 有帖子时拒删 / 空分区可删")
    void sectionManagement() throws Exception {
        MvcResult created = mockMvc.perform(post("/admin/sections")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "生活", "description", "日常", "sortOrder", 3))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(created).path("code").asInt()).isZero();
        long newSectionId = body(created).path("data").path("id").asLong();

        MvcResult duplicate = mockMvc.perform(post("/admin/sections")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "生活", "description", "重复", "sortOrder", 4))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(duplicate).path("code").asInt()).isEqualTo(40001);

        // D5：分区下还有帖子 → 拒绝删除
        MvcResult reject = mockMvc.perform(delete("/admin/sections/" + section.getId())
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(reject).path("code").asInt()).isEqualTo(40001);
        assertThat(body(reject).path("message").asText()).contains("还有");

        mockMvc.perform(delete("/admin/sections/" + newSectionId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());

        MvcResult renamed = mockMvc.perform(put("/admin/sections/" + section.getId())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "游戏区", "description", "改名", "sortOrder", 2))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(renamed).path("data").path("name").asText()).isEqualTo("游戏区");
    }

    @Test
    @DisplayName("禁言后旧 token 立刻不能发评论（D4），解禁后恢复")
    void muteBlocksCommentEvenWithOldToken() throws Exception {
        MvcResult muted = mockMvc.perform(post("/admin/users/" + member.getId() + "/mute")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("muted", true, "hours", 1))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(muted).path("data").path("muted").asBoolean()).isTrue();

        // memberToken 是禁言之前签发的，仍然有效；拦截器每次回查数据库状态 → 40302
        MvcResult blocked = mockMvc.perform(post("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "禁言期间不该成功"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(blocked).path("code").asInt()).isEqualTo(40302);

        // 禁言不影响浏览
        mockMvc.perform(get("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/admin/users/" + member.getId() + "/mute")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("muted", false))))
                .andExpect(status().isOk());

        MvcResult allowed = mockMvc.perform(post("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "解禁后可以发言"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(allowed).path("code").asInt()).isZero();
    }

    @Test
    @DisplayName("管理员删除他人违规评论")
    void adminDeletesOthersComment() throws Exception {
        MvcResult created = mockMvc.perform(post("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "违规评论"))))
                .andExpect(status().isOk())
                .andReturn();
        long commentId = body(created).path("data").path("id").asLong();

        MvcResult deleted = mockMvc.perform(delete("/admin/comments/" + commentId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(deleted).path("code").asInt()).isZero();
        assertThat(commentMapper.selectById(commentId)).isNull();
        assertThat(postMapper.selectById(post.getId()).getCommentCount()).isZero();
    }

    @Test
    @DisplayName("管理员删帖：级联清理评论与点赞")
    void deletePostCascades() throws Exception {
        MvcResult created = mockMvc.perform(post("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "待级联删除"))))
                .andExpect(status().isOk())
                .andReturn();
        long commentId = body(created).path("data").path("id").asLong();
        mockMvc.perform(post("/comments/" + commentId + "/like")
                        .header("Authorization", bearer(memberToken)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/admin/posts/" + post.getId())
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());

        assertThat(postMapper.selectById(post.getId())).isNull();
        assertThat(commentMapper.selectCount(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getPostId, post.getId()))).isZero();
    }

    @Test
    @DisplayName("用户列表支持关键字搜索与分页")
    void listUsers() throws Exception {
        MvcResult result = mockMvc.perform(get("/admin/users")
                        .param("keyword", "member")
                        .param("page", "1")
                        .param("size", "10")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = body(result).path("data");
        assertThat(data.path("total").asLong()).isEqualTo(1);
        assertThat(data.path("list").get(0).path("username").asText()).isEqualTo("member");
        assertThat(data.path("page").asLong()).isEqualTo(1);
    }

    @Test
    @DisplayName("评论审核列表：带所属帖子标题与作者，支持关键字")
    void listCommentsForReview() throws Exception {
        mockMvc.perform(post("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(memberToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "这是违规评论"))))
                .andExpect(status().isOk());

        MvcResult result = mockMvc.perform(get("/admin/comments")
                        .param("keyword", "违规")
                        .param("page", "1")
                        .param("size", "10")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = body(result).path("data");
        assertThat(data.path("total").asLong()).isEqualTo(1);
        JsonNode row = data.path("list").get(0);
        assertThat(row.path("postTitle").asText()).isEqualTo(post.getTitle());
        assertThat(row.path("author").path("nickname").asText()).isEqualTo(member.getNickname());
    }

    @Test
    @DisplayName("管理员不能禁言自己")
    void cannotMuteSelf() throws Exception {
        MvcResult result = mockMvc.perform(post("/admin/users/" + admin.getId() + "/mute")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("muted", true, "hours", 1))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40001);
    }

    @Test
    @DisplayName("限时转永久禁言，重新读取时无截止时间")
    void timedToPermanentMute() throws Exception {
        startTimedMute();
        changeMute(Map.of("muted", true));
        User stored = userMapper.selectById(member.getId());
        assertThat(stored.isMutedNow()).isTrue();
        assertThat(stored.getMuteUntil()).isNull();
    }

    @Test
    @DisplayName("限时禁言后解禁，清空已保存的截止时间")
    void unmuteClearsDeadline() throws Exception {
        startTimedMute();
        changeMute(Map.of("muted", false));
        User stored = userMapper.selectById(member.getId());
        assertThat(stored.isMutedNow()).isFalse();
        assertThat(stored.getMuteUntil()).isNull();
    }

    @Test
    @DisplayName("不能禁言其他管理员")
    void cannotMuteOtherAdmin() throws Exception {
        User otherAdmin = newUser("admin2", "ADMIN");
        MvcResult result = mockMvc.perform(post("/admin/users/{id}/mute", otherAdmin.getId())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("muted", true, "hours", 1))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40301);
        assertThat(userMapper.selectById(otherAdmin.getId()).isMutedNow()).isFalse();
    }

    private void startTimedMute() throws Exception {
        changeMute(Map.of("muted", true, "hours", 1));
        assertThat(userMapper.selectById(member.getId()).getMuteUntil()).isNotNull();
    }

    private void changeMute(Map<String, Object> request) throws Exception {
        MvcResult result = mockMvc.perform(post("/admin/users/{id}/mute", member.getId())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isOk()).andReturn();
        assertThat(body(result).get("code").asInt()).isZero();
    }
}
