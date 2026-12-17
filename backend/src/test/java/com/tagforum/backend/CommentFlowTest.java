package com.tagforum.backend;

import com.fasterxml.jackson.databind.JsonNode;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 模块④：评论、楼中楼、点赞、评论计数维护。 */
class CommentFlowTest extends ApiTestSupport {

    private User author;
    private User other;
    private Post post;
    private String token;
    private String otherToken;

    @BeforeEach
    void setUp() throws Exception {
        author = newUser("author", "USER");
        other = newUser("other", "USER");
        Section section = newSection("技术");
        post = newPost(section.getId(), author.getId(), "求助：这个配置怎么改");
        token = login("author", PASSWORD);
        otherToken = login("other", PASSWORD);
    }

    @Test
    @DisplayName("发评论 → 回复 → 列表返回楼层与楼中楼")
    void createReplyAndList() throws Exception {
        MvcResult created = mockMvc.perform(post("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "顶一下"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode comment = body(created).path("data");
        assertThat(body(created).path("code").asInt()).isZero();
        long commentId = comment.path("id").asLong();
        assertThat(comment.path("author").path("nickname").asText()).isEqualTo(author.getNickname());

        MvcResult replied = mockMvc.perform(post("/comments/" + commentId + "/replies")
                        .header("Authorization", bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "同意"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(replied).path("data").path("replyToNickname").asText())
                .isEqualTo(author.getNickname());

        MvcResult list = mockMvc.perform(get("/posts/" + post.getId() + "/comments"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = body(list).path("data");
        // total = 全部评论数（含楼中楼），list = 当前页的一级楼层
        assertThat(data.path("total").asLong()).isEqualTo(2);
        assertThat(data.path("page").asLong()).isEqualTo(1);
        JsonNode floors = data.path("list");
        assertThat(floors).hasSize(1);
        assertThat(floors.get(0).path("content").asText()).isEqualTo("顶一下");
        assertThat(floors.get(0).path("replies")).hasSize(1);
        assertThat(floors.get(0).path("replies").get(0).path("content").asText()).isEqualTo("同意");

        // D1：评论数冗余列由评论服务维护
        assertThat(postMapper.selectById(post.getId()).getCommentCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("点赞 toggle：赞 → 取消，计数同步")
    void toggleLike() throws Exception {
        long commentId = createComment(token, "点赞测试");

        MvcResult first = mockMvc.perform(post("/comments/" + commentId + "/like")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(first).path("data").path("liked").asBoolean()).isTrue();
        assertThat(body(first).path("data").path("likeCount").asLong()).isEqualTo(1);

        MvcResult second = mockMvc.perform(post("/comments/" + commentId + "/like")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(second).path("data").path("liked").asBoolean()).isFalse();
        assertThat(body(second).path("data").path("likeCount").asLong()).isZero();
    }

    @Test
    @DisplayName("楼中楼不支持点赞：返回 40001（契约缺口5）")
    void likeReplyIsRejected() throws Exception {
        long floorId = createComment(token, "楼层本体");
        MvcResult replied = mockMvc.perform(post("/comments/" + floorId + "/replies")
                        .header("Authorization", bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "同意"))))
                .andExpect(status().isOk())
                .andReturn();
        long replyId = body(replied).path("data").path("id").asLong();

        mockMvc.perform(post("/comments/" + replyId + "/like")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    @DisplayName("未登录看列表：liked 恒为 false，但不报错")
    void listAsGuest() throws Exception {
        long commentId = createComment(token, "游客可见");
        mockMvc.perform(post("/comments/" + commentId + "/like").header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        MvcResult list = mockMvc.perform(get("/posts/" + post.getId() + "/comments"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode first = body(list).path("data").path("list").get(0);
        assertThat(first.path("likeCount").asLong()).isEqualTo(1);
        assertThat(first.path("liked").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("删一级楼层连带删楼中楼，计数归零")
    void deleteRootCascadesReplies() throws Exception {
        long commentId = createComment(token, "会被删掉的楼层");
        mockMvc.perform(post("/comments/" + commentId + "/replies")
                        .header("Authorization", bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "跟着一起删"))))
                .andExpect(status().isOk());
        assertThat(postMapper.selectById(post.getId()).getCommentCount()).isEqualTo(2);

        mockMvc.perform(delete("/comments/" + commentId).header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        MvcResult list = mockMvc.perform(get("/posts/" + post.getId() + "/comments"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(list).path("data").path("list")).isEmpty();
        assertThat(body(list).at("/data/rootTotal").intValue()).isZero();
        assertThat(body(list).at("/data/total").intValue()).isZero();
        assertThat(postMapper.selectById(post.getId()).getCommentCount()).isZero();
    }

    @Test
    @DisplayName("楼中楼里二次回复：replyToNickname 指向被回复者，楼层仍挂在一级楼层下")
    void replyToNestedReply() throws Exception {
        long floorId = createComment(token, "一级楼层");

        MvcResult firstReply = mockMvc.perform(post("/comments/" + floorId + "/replies")
                        .header("Authorization", bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "二楼回复"))))
                .andExpect(status().isOk())
                .andReturn();
        long replyId = body(firstReply).path("data").path("id").asLong();

        // 前端行为：路径传楼层 id，body 里用 replyToCommentId 指定具体回复谁
        MvcResult secondReply = mockMvc.perform(post("/comments/" + floorId + "/replies")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "回复二楼", "replyToCommentId", replyId))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(secondReply).path("data").path("replyToNickname").asText())
                .isEqualTo(other.getNickname());

        MvcResult list = mockMvc.perform(get("/posts/" + post.getId() + "/comments"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode floor = body(list).path("data").path("list").get(0);
        assertThat(floor.path("id").asLong()).isEqualTo(floorId);
        assertThat(floor.path("replies")).hasSize(2);
    }

    @Test
    @DisplayName("删别人的评论返回 40301")
    void deleteOthersComment() throws Exception {
        long commentId = createComment(otherToken, "别人的评论");
        MvcResult result = mockMvc.perform(delete("/comments/" + commentId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40301);
    }

    @Test
    @DisplayName("给不存在的帖子发评论返回 40401")
    void commentOnMissingPost() throws Exception {
        MvcResult result = mockMvc.perform(post("/posts/999999/comments")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "无效帖子"))))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(body(result).path("code").asInt()).isEqualTo(40401);
    }

    private long createComment(String token, String content) throws Exception {
        MvcResult result = mockMvc.perform(post("/posts/" + post.getId() + "/comments")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", content))))
                .andExpect(status().isOk())
                .andReturn();
        return body(result).path("data").path("id").asLong();
    }

    @Test
    @DisplayName("一层十条回复只占一页，越界查询保留两个计数")
    void repliesDoNotAddPages() throws Exception {
        long root = createComment(token, "楼层");
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/comments/{id}/replies", root)
                            .header("Authorization", bearer(otherToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("content", "回复" + i))))
                    .andExpect(jsonPath("$.code").value(0));
        }
        String path = "/posts/" + post.getId() + "/comments?size=10&page=";
        mockMvc.perform(get(path + 1))
                .andExpect(jsonPath("$.data.total").value(11))
                .andExpect(jsonPath("$.data.rootTotal").value(1))
                .andExpect(jsonPath("$.data.list.length()").value(1))
                .andExpect(jsonPath("$.data.list[0].replies.length()").value(10));
        mockMvc.perform(get(path + 2))
                .andExpect(jsonPath("$.data.total").value(11))
                .andExpect(jsonPath("$.data.rootTotal").value(1))
                .andExpect(jsonPath("$.data.list").isEmpty());
    }

    @Test
    @DisplayName("跨页只返回本页楼层和回复，点赞统计区分用户")
    void pageScopedRepliesAndLikes() throws Exception {
        long first = createComment(token, "第一页");
        long second = createComment(otherToken, "第二页");
        mockMvc.perform(post("/comments/{id}/replies", second)
                        .header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "只在第二页"))))
                .andExpect(jsonPath("$.code").value(0));
        for (String who : new String[]{token, otherToken}) {
            mockMvc.perform(post("/comments/{id}/like", second).header("Authorization", bearer(who)))
                    .andExpect(jsonPath("$.code").value(0));
        }
        String path = "/posts/" + post.getId() + "/comments?size=1&page=";
        mockMvc.perform(get(path + 1).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.list.length()").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(first))
                .andExpect(jsonPath("$.data.list[0].replies").isEmpty())
                .andExpect(jsonPath("$.data.list[0].likeCount").value(0));
        mockMvc.perform(get(path + 2).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.rootTotal").value(2))
                .andExpect(jsonPath("$.data.list[0].id").value(second))
                .andExpect(jsonPath("$.data.list[0].replies[0].content").value("只在第二页"))
                .andExpect(jsonPath("$.data.list[0].likeCount").value(2))
                .andExpect(jsonPath("$.data.list[0].liked").value(true));
    }
}
