package com.tagforum.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.tagforum.backend.common.AccountConst;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.entity.Section;
import com.tagforum.backend.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ContentFlowTest extends ApiTestSupport {

    @Test
    void publishedPostAppearsInSectionTagAndSearchResults() throws Exception {
        Section tech = newSection("编程");
        Section games = newSection("游戏");
        User author = newUser("publisher", AccountConst.ROLE_USER);
        String token = login(author.getUsername(), PASSWORD);

        JsonNode first = body(publish(token, Map.of(
                "sectionId", tech.getId(), "title", "第一次装环境", "content", "参考配置与中文教程",
                "newTags", List.of(" 环境配置 "))).andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.content").value("参考配置与中文教程"))
                .andExpect(jsonPath("$.data.author.nickname").value(author.getNickname()))
                .andExpect(jsonPath("$.data.updatedAt").isString())
                .andReturn()).path("data");
        long postId = first.path("id").asLong();
        long tagId = first.path("tags").get(0).path("id").asLong();

        publish(token, Map.of("sectionId", games.getId(), "title", "游戏配置", "content", "新存档",
                "tagIds", List.of(tagId), "newTags", List.of("环境配置", "经验分享")))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.tags.length()").value(2));

        mockMvc.perform(get("/sections"))
                .andExpect(jsonPath("$.data[0].id").value(tech.getId()))
                .andExpect(jsonPath("$.data[0].postCount").value(1))
                .andExpect(jsonPath("$.data[1].postCount").value(1));
        mockMvc.perform(get("/sections/{id}/posts", tech.getId()))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(postId))
                .andExpect(jsonPath("$.data.list[0].content").doesNotExist());
        mockMvc.perform(get("/tags/{id}/posts", tagId).param("size", "1").param("page", "2"))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.list[0].id").value(postId));
        mockMvc.perform(get("/tags/hot"))
                .andExpect(jsonPath("$.data[0].id").value(tagId))
                .andExpect(jsonPath("$.data[0].postCount").value(2));
        mockMvc.perform(get("/search").param("keyword", "配置").param("tagId", Long.toString(tagId))
                        .param("sectionId", tech.getId().toString()))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(postId))
                .andExpect(jsonPath("$.data.list[0].sectionName").value(tech.getName()));
        mockMvc.perform(get("/search").param("keyword", "配置"))
                .andExpect(jsonPath("$.data.total").value(2));
    }

    @Test
    void tagKeywordSearchMatchesExistingTags() throws Exception {
        Section section = newSection("打标");
        User author = newUser("tagger", AccountConst.ROLE_USER);
        String token = login(author.getUsername(), PASSWORD);
        publish(token, Map.of("sectionId", section.getId(), "title", "装环境", "content", "x",
                "newTags", List.of("环境配置"))).andExpect(status().isOk());
        publish(token, Map.of("sectionId", section.getId(), "title", "求带飞", "content", "y",
                "newTags", List.of("新手求助"))).andExpect(status().isOk());

        // 关键词命中：只返回名称包含"配置"的标签，带帖数
        mockMvc.perform(get("/tags").param("keyword", "配置"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("环境配置"))
                .andExpect(jsonPath("$.data[0].postCount").value(1));
        // 空关键词退化为热门标签
        mockMvc.perform(get("/tags"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void detailIncrementsViewsAndHotSortingUsesCommentCountBeforePagination() throws Exception {
        Section section = newSection("热度测试");
        User author = newUser("hot_author", AccountConst.ROLE_USER);
        Post older = newPost(section.getId(), author.getId(), "热门");
        Post newer = newPost(section.getId(), author.getId(), "最新");
        older.setCommentCount(2);
        older.setCreatedAt(newer.getCreatedAt().minusMinutes(1));
        postMapper.updateById(older);

        mockMvc.perform(get("/posts/{id}", newer.getId()))
                .andExpect(jsonPath("$.data.viewCount").value(1))
                .andExpect(jsonPath("$.data.createdAt").isString());
        mockMvc.perform(get("/posts/{id}", newer.getId()))
                .andExpect(jsonPath("$.data.viewCount").value(2));
        mockMvc.perform(get("/sections/{id}/posts", section.getId()).param("sort", "hot").param("size", "1"))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.list[0].id").value(older.getId()));
        mockMvc.perform(get("/search").param("size", "101"))
                .andExpect(jsonPath("$.data.size").value(100))
                .andExpect(jsonPath("$.data.list[0].id").value(newer.getId()));
        mockMvc.perform(get("/search").param("sort", "unknown"))
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void editAndDeleteRequireOwnershipAndDeletionCleansUpRelations() throws Exception {
        Section first = newSection("原分区");
        Section second = newSection("新分区");
        User author = newUser("post_owner", AccountConst.ROLE_USER);
        User other = newUser("post_other", AccountConst.ROLE_USER);
        String token = login(author.getUsername(), PASSWORD);
        String otherToken = login(other.getUsername(), PASSWORD);
        JsonNode created = body(publish(token, Map.of("sectionId", first.getId(),
                "title", "原始标题", "content", "原始正文", "newTags", List.of("原标签")))
                .andExpect(jsonPath("$.code").value(0)).andReturn()).path("data");
        long postId = created.path("id").asLong();
        long oldTagId = created.path("tags").get(0).path("id").asLong();

        edit(postId, otherToken, Map.of("title", "无权限"))
                .andExpect(jsonPath("$.code").value(40301));
        mockMvc.perform(delete("/posts/{id}", postId).header("Authorization", bearer(otherToken)))
                .andExpect(jsonPath("$.code").value(40301));
        edit(postId, token, Map.of("tagIds", List.of()))
                .andExpect(jsonPath("$.code").value(40001));
        edit(postId, token, Map.of("title", "新标题"))
                .andExpect(jsonPath("$.data.content").value("原始正文"))
                .andExpect(jsonPath("$.data.tags[0].id").value(oldTagId));
        edit(postId, token, Map.of("sectionId", second.getId(), "newTags", List.of("新标签")))
                .andExpect(jsonPath("$.data.sectionId").value(second.getId()))
                .andExpect(jsonPath("$.data.tags[0].name").value("新标签"));
        mockMvc.perform(get("/tags/{id}/posts", oldTagId))
                .andExpect(jsonPath("$.data.total").value(0));

        long commentId = body(mockMvc.perform(post("/posts/{id}/comments", postId)
                        .header("Authorization", bearer(otherToken)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("content", "这是评论"))))
                .andExpect(jsonPath("$.code").value(0)).andReturn()).path("data").path("id").asLong();
        mockMvc.perform(post("/comments/{id}/like", commentId).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.data.liked").value(true));

        mockMvc.perform(delete("/posts/{id}", postId).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/posts/{id}", postId))
                .andExpect(jsonPath("$.code").value(40401));
        mockMvc.perform(get("/tags/hot"))
                .andExpect(jsonPath("$.data").isEmpty());
        assertThat(commentMapper.selectById(commentId)).isNull();
        assertThat(commentLikeMapper.selectCount(null)).isZero();
    }

    @Test
    void validatesTagsAndAppliesMuteToAnExistingToken() throws Exception {
        Section section = newSection("权限测试");
        User author = newUser("muted_poster", AccountConst.ROLE_USER);
        String token = login(author.getUsername(), PASSWORD);
        Map<String, Object> noTags = Map.of("sectionId", section.getId(), "title", "标题", "content", "内容");
        publish(null, noTags).andExpect(jsonPath("$.code").value(40101));
        publish(token, noTags).andExpect(jsonPath("$.code").value(40001));
        publish(token, Map.of("sectionId", section.getId(), "title", "标题", "content", "内容",
                        "tagIds", List.of(9_999_999L)))
                .andExpect(jsonPath("$.code").value(40001));
        publish(token, Map.of("sectionId", section.getId(), "title", "标题", "content", "内容",
                        "newTags", List.of("甲", "乙", "丙", "丁")))
                .andExpect(jsonPath("$.code").value(40001));

        author.setStatus(AccountConst.STATUS_MUTED);
        userMapper.updateById(author);
        publish(token, Map.of("sectionId", section.getId(), "title", "标题", "content", "内容",
                        "newTags", List.of("标签")))
                .andExpect(jsonPath("$.code").value(40302));
        mockMvc.perform(get("/search")).andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void searchTreatsLikeWildcardsAsLiteralInput() throws Exception {
        Section section = newSection("符号测试");
        User author = newUser("symbols", AccountConst.ROLE_USER);
        Post matched = newPost(section.getId(), author.getId(), "CPU 90%_! 使用率");
        newPost(section.getId(), author.getId(), "CPU 90abc 说明");

        mockMvc.perform(get("/search").param("keyword", "cpu 90%_!"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(matched.getId()));
    }

    @Test
    void hydratedPagePreservesOrderAndDoesNotDuplicatePostsWithMultipleTags() throws Exception {
        Section section = newSection("分页关联查询");
        User author = newUser("page_author", AccountConst.ROLE_USER);
        String token = login(author.getUsername(), PASSWORD);
        Map<String, Object> payload = Map.of("sectionId", section.getId(), "title", "分页测试",
                "content", "正文", "newTags", List.of("标签甲", "标签乙", "标签丙"));
        long older = body(publish(token, payload).andExpect(jsonPath("$.code").value(0)).andReturn())
                .path("data").path("id").asLong();
        long newer = body(publish(token, payload).andExpect(jsonPath("$.code").value(0)).andReturn())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/sections/{id}/posts", section.getId()).param("size", "2"))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.list.length()").value(2))
                .andExpect(jsonPath("$.data.list[0].id").value(newer))
                .andExpect(jsonPath("$.data.list[0].tags.length()").value(3))
                .andExpect(jsonPath("$.data.list[0].content").doesNotExist())
                .andExpect(jsonPath("$.data.list[1].id").value(older));
        mockMvc.perform(get("/sections/{id}/posts", section.getId()).param("size", "2").param("page", "2"))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.list").isEmpty());
    }

    private ResultActions publish(String token, Map<String, Object> payload) throws Exception {
        var request = post("/posts").contentType(MediaType.APPLICATION_JSON).content(json(payload));
        if (token != null) {
            request.header("Authorization", bearer(token));
        }
        return mockMvc.perform(request);
    }

    private ResultActions edit(long id, String token, Map<String, Object> payload) throws Exception {
        return mockMvc.perform(put("/posts/{id}", id).header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(json(payload)));
    }
}
