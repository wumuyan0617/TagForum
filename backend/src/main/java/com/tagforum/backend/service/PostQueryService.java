package com.tagforum.backend.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tagforum.backend.common.BizException;
import com.tagforum.backend.common.ErrorCode;
import com.tagforum.backend.dto.AuthorVO;
import com.tagforum.backend.dto.PageVO;
import com.tagforum.backend.dto.PostDetailVO;
import com.tagforum.backend.dto.PostListItemVO;
import com.tagforum.backend.dto.SectionVO;
import com.tagforum.backend.dto.TagVO;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.mapper.PostMapper;
import com.tagforum.backend.mapper.PostReadRow;
import com.tagforum.backend.mapper.PostTagMapper;
import com.tagforum.backend.mapper.PostTagReadRow;
import com.tagforum.backend.mapper.SectionMapper;
import com.tagforum.backend.mapper.TagMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PostQueryService {

    private final PostMapper postMapper;
    private final SectionMapper sectionMapper;
    private final TagMapper tagMapper;
    private final PostTagMapper postTagMapper;

    public PostQueryService(PostMapper postMapper, SectionMapper sectionMapper, TagMapper tagMapper,
                            PostTagMapper postTagMapper) {
        this.postMapper = postMapper;
        this.sectionMapper = sectionMapper;
        this.tagMapper = tagMapper;
        this.postTagMapper = postTagMapper;
    }

    public List<SectionVO> listSections() {
        return sectionMapper.selectPublicSections();
    }

    public List<TagVO> hotTags() {
        return tagMapper.selectHot();
    }

    /** 发帖打标的标签候选：关键词模糊匹配已有标签，空关键词退化为热门标签。 */
    public List<TagVO> searchTags(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return hotTags();
        }
        String pattern = "%" + keyword.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return tagMapper.selectByKeyword(pattern);
    }

    @Transactional(readOnly = true)
    public PageVO<PostListItemVO> listBySection(Long sectionId, String sort, int page, int size) {
        if (sectionMapper.selectById(sectionId) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "分区不存在");
        }
        return search(null, null, sectionId, sort, page, size);
    }

    @Transactional(readOnly = true)
    public PageVO<PostListItemVO> listByTag(Long tagId, String sort, int page, int size) {
        if (tagMapper.selectById(tagId) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "标签不存在");
        }
        return search(null, tagId, null, sort, page, size);
    }

    @Transactional(readOnly = true)
    public PageVO<PostListItemVO> search(String keyword, Long tagId, Long sectionId,
                                         String sort, int page, int size) {
        int current = Math.max(page, 1);
        int pageSize = size <= 0 ? 20 : Math.min(size, 100);
        // 先取 ID，分区的最新分页可以只扫描覆盖索引，再读取当前页的展示字段。
        LambdaQueryWrapper<Post> query = Wrappers.<Post>lambdaQuery()
                .select(Post::getId)
                .eq(sectionId != null, Post::getSectionId, sectionId);
        if (tagId != null) {
            query.apply("EXISTS (SELECT 1 FROM t_post_tag pt WHERE pt.post_id = t_post.id AND pt.tag_id = {0})",
                    tagId);
        }
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            query.apply("(LOWER(title) LIKE LOWER({0}) ESCAPE '!' OR LOWER(content) LIKE LOWER({0}) ESCAPE '!')",
                    pattern);
        }
        switch (sort) {
            case "new" -> query.orderByDesc(Post::getCreatedAt, Post::getId);
            case "hot" -> query.last("ORDER BY (comment_count * 3 + view_count) DESC, created_at DESC, id DESC");
            default -> throw new BizException(ErrorCode.BAD_REQUEST, "排序方式只能是 new 或 hot");
        }

        Page<Post> result = postMapper.selectPage(new Page<>(current, pageSize), query);
        List<Long> ids = result.getRecords().stream().map(Post::getId).toList();
        return PageVO.of(loadListItems(ids), result.getTotal(), current, pageSize);
    }

    @Transactional
    public PostDetailVO readPost(Long id) {
        if (postMapper.incrementViewCount(id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        return loadDetail(id);
    }

    PostDetailVO loadDetail(Long id) {
        List<Long> ids = List.of(id);
        PostReadRow post = postMapper.selectReadRows(ids, true).stream().findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "帖子不存在"));
        List<TagVO> tags = loadTagsForPosts(ids).getOrDefault(id, List.of());
        return new PostDetailVO(toListItem(post, tags), post.content(), post.updatedAt());
    }

    private List<PostListItemVO> loadListItems(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, PostReadRow> rows = postMapper.selectReadRows(ids, false).stream()
                .collect(Collectors.toMap(PostReadRow::id, post -> post));
        Map<Long, List<TagVO>> tags = loadTagsForPosts(ids);
        // IN 查询的返回顺序不固定，按分页查询的顺序组装响应。
        return ids.stream().map(id -> toListItem(rows.get(id), tags.getOrDefault(id, List.of()))).toList();
    }

    private PostListItemVO toListItem(PostReadRow post, List<TagVO> tags) {
        String nickname = post.nickname() == null ? "已注销用户" : post.nickname();
        return new PostListItemVO(post.id(), post.title(), new AuthorVO(post.userId(), nickname),
                post.sectionId(), post.sectionName(), tags, post.commentCount(), post.viewCount(), post.createdAt());
    }

    private Map<Long, List<TagVO>> loadTagsForPosts(List<Long> ids) {
        Map<Long, List<TagVO>> byPost = new HashMap<>();
        for (PostTagReadRow tag : postTagMapper.selectTagsForPosts(ids)) {
            byPost.computeIfAbsent(tag.postId(), id -> new ArrayList<>())
                    .add(new TagVO(tag.tagId(), tag.name(), null));
        }
        return byPost;
    }
}
