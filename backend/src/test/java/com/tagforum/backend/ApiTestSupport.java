package com.tagforum.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tagforum.backend.common.AccountConst;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.entity.Section;
import com.tagforum.backend.entity.User;
import com.tagforum.backend.mapper.CommentLikeMapper;
import com.tagforum.backend.mapper.CommentMapper;
import com.tagforum.backend.mapper.PostMapper;
import com.tagforum.backend.mapper.SectionMapper;
import com.tagforum.backend.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 接口测试基类：H2 内存库 + MockMvc，不需要 Docker/MySQL。
 * 每个用例在事务里跑、结束回滚，用例之间互不影响。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class ApiTestSupport {

    protected static final String PASSWORD = "12345678";

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected UserMapper userMapper;
    @Autowired
    protected PostMapper postMapper;
    @Autowired
    protected SectionMapper sectionMapper;
    @Autowired
    protected CommentMapper commentMapper;
    @Autowired
    protected CommentLikeMapper commentLikeMapper;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    /** 直接造一个已启用账号（密码固定 12345678）。 */
    protected User newUser(String username, String role) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setNickname(username + "昵称");
        user.setRole(role);
        user.setStatus(AccountConst.STATUS_NORMAL);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        return user;
    }

    protected Section newSection(String name) {
        Section section = new Section();
        section.setName(name);
        section.setDescription(name + " 简介");
        section.setSortOrder(1);
        section.setCreatedAt(LocalDateTime.now());
        sectionMapper.insert(section);
        return section;
    }

    /** 帖子接口属于 C 的模块，A 的测试直接插库造数据。 */
    protected Post newPost(Long sectionId, Long userId, String title) {
        Post post = new Post();
        post.setSectionId(sectionId);
        post.setUserId(userId);
        post.setTitle(title);
        post.setContent(title + " 的正文");
        post.setViewCount(0);
        post.setCommentCount(0);
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(LocalDateTime.now());
        postMapper.insert(post);
        return post;
    }

    /** 走真实登录接口拿 token，顺便验证登录链路。 */
    protected String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return body(result).path("data").path("token").asText();
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }

    /** 对象转 JSON 字符串，省掉每处 writeValueAsString。 */
    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    /** 解析响应体为 JsonNode（统一响应结构）。 */
    protected JsonNode body(MvcResult result) throws Exception {
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(content);
    }
}
