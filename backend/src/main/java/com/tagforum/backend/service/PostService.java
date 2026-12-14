package com.tagforum.backend.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tagforum.backend.common.BizException;
import com.tagforum.backend.common.CurrentUser;
import com.tagforum.backend.common.ErrorCode;
import com.tagforum.backend.dto.CreatePostReq;
import com.tagforum.backend.dto.PostDetailVO;
import com.tagforum.backend.dto.UpdatePostReq;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.entity.PostTag;
import com.tagforum.backend.mapper.PostMapper;
import com.tagforum.backend.mapper.PostTagMapper;
import com.tagforum.backend.mapper.SectionMapper;
import com.tagforum.backend.mapper.TagMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Service
public class PostService {

    private final PostMapper postMapper;
    private final SectionMapper sectionMapper;
    private final TagMapper tagMapper;
    private final PostTagMapper postTagMapper;
    private final PostQueryService postQueries;
    private final AdminService adminService;

    public PostService(PostMapper postMapper, SectionMapper sectionMapper, TagMapper tagMapper,
                       PostTagMapper postTagMapper, PostQueryService postQueries, AdminService adminService) {
        this.postMapper = postMapper;
        this.sectionMapper = sectionMapper;
        this.tagMapper = tagMapper;
        this.postTagMapper = postTagMapper;
        this.postQueries = postQueries;
        this.adminService = adminService;
    }

    // 同名标签可能由并发事务刚提交，组装响应时需要读到该标签。
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PostDetailVO create(CreatePostReq req) {
        Long authorId = CurrentUser.requireId();
        requireSection(req.sectionId());
        String content = validateContent(req.content());
        Set<Long> tagIds = resolveTags(req.tagIds(), req.newTags());

        LocalDateTime now = LocalDateTime.now();
        Post post = new Post();
        post.setUserId(authorId);
        post.setSectionId(req.sectionId());
        post.setTitle(req.title().strip());
        post.setContent(content);
        post.setCommentCount(0);
        post.setViewCount(0);
        post.setCreatedAt(now);
        post.setUpdatedAt(now);
        postMapper.insert(post);
        postTagMapper.insertForPost(post.getId(), tagIds);
        return postQueries.loadDetail(post.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PostDetailVO update(Long id, UpdatePostReq req) {
        Post post = requireOwnedPost(id);
        if (req.sectionId() != null && !req.sectionId().equals(post.getSectionId())) {
            requireSection(req.sectionId());
            post.setSectionId(req.sectionId());
        }
        if (req.title() != null) {
            if (req.title().isBlank()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "标题不能为空");
            }
            post.setTitle(req.title().strip());
        }
        if (req.content() != null) {
            post.setContent(validateContent(req.content()));
        }
        if (req.tagIds() != null || req.newTags() != null) {
            Set<Long> tagIds = resolveTags(req.tagIds(), req.newTags());
            postTagMapper.delete(Wrappers.<PostTag>lambdaQuery().eq(PostTag::getPostId, id));
            postTagMapper.insertForPost(id, tagIds);
        }
        post.setUpdatedAt(LocalDateTime.now());
        postMapper.updateById(post);
        return postQueries.loadDetail(id);
    }

    @Transactional
    public void delete(Long id) {
        requireOwnedPost(id);
        adminService.deletePost(id);
    }

    private void requireSection(Long id) {
        if (sectionMapper.lockById(id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "分区不存在");
        }
    }

    private Post requireOwnedPost(Long id) {
        Long userId = CurrentUser.requireId();
        Post post = postMapper.selectForUpdate(id);
        if (post == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        if (!userId.equals(post.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能操作自己的帖子");
        }
        return post;
    }

    private String validateContent(String input) {
        String content = input.strip();
        if (content.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "正文不能为空");
        }
        if (content.getBytes(StandardCharsets.UTF_8).length > 65_535) {
            throw new BizException(ErrorCode.BAD_REQUEST, "正文超过最大存储长度");
        }
        return content;
    }

    private Set<Long> resolveTags(List<Long> tagIds, List<String> newTags) {
        Set<Long> ids = new LinkedHashSet<>(tagIds == null ? List.of() : tagIds);
        if (ids.size() > 3 || (!ids.isEmpty() && tagMapper.selectBatchIds(ids).size() != ids.size())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择有效的 1–3 个标签");
        }

        Set<String> names = new TreeSet<>();
        if (newTags != null) {
            for (String name : newTags) {
                String normalized = name.strip();
                if (normalized.isEmpty() || normalized.length() > 20) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "标签名须为 1–20 个字符");
                }
                names.add(normalized);
            }
        }
        for (String name : names) {
            tagMapper.insertIfNew(name);
            ids.add(tagMapper.selectIdByNameForUpdate(name));
            if (ids.size() > 3) {
                throw new BizException(ErrorCode.BAD_REQUEST, "请选择 1–3 个标签");
            }
        }
        if (ids.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择 1–3 个标签");
        }
        return ids;
    }
}
