package com.tagforum.backend.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tagforum.backend.common.AccountConst;
import com.tagforum.backend.common.BizException;
import com.tagforum.backend.common.CurrentUser;
import com.tagforum.backend.common.ErrorCode;
import com.tagforum.backend.dto.AdminCommentVO;
import com.tagforum.backend.dto.AdminUserVO;
import com.tagforum.backend.dto.AuthorVO;
import com.tagforum.backend.dto.MuteReq;
import com.tagforum.backend.dto.PageVO;
import com.tagforum.backend.dto.SectionReq;
import com.tagforum.backend.dto.SectionVO;
import com.tagforum.backend.entity.Comment;
import com.tagforum.backend.entity.CommentLike;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.entity.PostTag;
import com.tagforum.backend.entity.Section;
import com.tagforum.backend.entity.User;
import com.tagforum.backend.mapper.CommentLikeMapper;
import com.tagforum.backend.mapper.CommentMapper;
import com.tagforum.backend.mapper.PostMapper;
import com.tagforum.backend.mapper.PostTagMapper;
import com.tagforum.backend.mapper.SectionMapper;
import com.tagforum.backend.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 模块⑤：管理端。
 *
 * <p>三个决策落在这里：
 * <ul>
 *   <li><b>D3</b> 禁言到期惰性判断，不写定时任务（见 User#isMutedNow）；</li>
 *   <li><b>D5</b> 分区下还有帖子时拒绝删除，返回 40001，避免误删一整个分区的数据；</li>
 *   <li>删帖级联：评论、点赞、标签关联一并清理，不留孤儿数据。</li>
 * </ul>
 */
@Service
public class AdminService {

    private final SectionMapper sectionMapper;
    private final PostMapper postMapper;
    private final CommentMapper commentMapper;
    private final CommentLikeMapper commentLikeMapper;
    private final PostTagMapper postTagMapper;
    private final UserMapper userMapper;
    private final CommentService commentService;

    public AdminService(SectionMapper sectionMapper,
                        PostMapper postMapper,
                        CommentMapper commentMapper,
                        CommentLikeMapper commentLikeMapper,
                        PostTagMapper postTagMapper,
                        UserMapper userMapper,
                        CommentService commentService) {
        this.sectionMapper = sectionMapper;
        this.postMapper = postMapper;
        this.commentMapper = commentMapper;
        this.commentLikeMapper = commentLikeMapper;
        this.postTagMapper = postTagMapper;
        this.userMapper = userMapper;
        this.commentService = commentService;
    }

    @Transactional
    public SectionVO createSection(SectionReq req) {
        ensureSectionNameAvailable(req.name(), null);
        Section section = new Section();
        section.setName(req.name());
        section.setDescription(req.description());
        section.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
        section.setCreatedAt(LocalDateTime.now());
        sectionMapper.insert(section);
        return SectionVO.of(section, 0);
    }

    @Transactional
    public SectionVO updateSection(Long id, SectionReq req) {
        Section section = sectionMapper.selectById(id);
        if (section == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "分区不存在");
        }
        ensureSectionNameAvailable(req.name(), id);
        section.setName(req.name());
        section.setDescription(req.description());
        if (req.sortOrder() != null) {
            section.setSortOrder(req.sortOrder());
        }
        sectionMapper.updateById(section);
        return SectionVO.of(section, countPosts(id));
    }

    @Transactional
    public void deleteSection(Long id) {
        if (sectionMapper.lockById(id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "分区不存在");
        }
        long posts = countPosts(id);
        if (posts > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "该分区下还有 " + posts + " 个帖子，请先删除或迁移后再删分区");
        }
        sectionMapper.deleteById(id);
    }

    /** 管理员删除违规帖：级联清理评论、点赞、标签关联。返回连带删除的评论数。 */
    @Transactional
    public int deletePost(Long postId) {
        Post post = postMapper.selectForUpdate(postId);
        if (post == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        List<Comment> comments = commentMapper.selectList(
                Wrappers.<Comment>lambdaQuery().eq(Comment::getPostId, postId));
        if (!comments.isEmpty()) {
            List<Long> commentIds = comments.stream().map(Comment::getId).toList();
            commentLikeMapper.delete(Wrappers.<CommentLike>lambdaQuery()
                    .in(CommentLike::getCommentId, commentIds));
            commentMapper.deleteByIds(commentIds);
        }
        postTagMapper.delete(Wrappers.<PostTag>lambdaQuery().eq(PostTag::getPostId, postId));
        postMapper.deleteById(postId);
        return comments.size();
    }

    /** 管理员删除违规评论：复用评论模块的删除逻辑（管理员身份放行作者校验）。 */
    public void deleteComment(Long commentId) {
        commentService.delete(commentId);
    }

    /**
     * 违规评论审核列表（GET /api/admin/comments）。
     *
     * <p>原 api-design 只定义了"删除违规评论"，没定义列表；B 的管理后台需要列表才能审核，
     * 这里按 {@code AdminCommentRow} 的字段补齐：带上所属帖子标题，方便管理员判断上下文。
     */
    public PageVO<AdminCommentVO> listComments(String keyword, long page, long size) {
        long current = Math.max(page, 1);
        long pageSize = size <= 0 ? 20 : Math.min(size, 100);

        LambdaQueryWrapper<Comment> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(Comment::getContent, keyword.trim());
        }
        wrapper.orderByDesc(Comment::getId);

        IPage<Comment> result = commentMapper.selectPage(new Page<>(current, pageSize), wrapper);
        List<Comment> records = result.getRecords();
        if (records.isEmpty()) {
            return PageVO.of(List.of(), result.getTotal(), result.getCurrent(), result.getSize());
        }

        // 批量取帖子标题与作者昵称，避免逐条查询
        Set<Long> postIds = records.stream().map(Comment::getPostId).collect(Collectors.toSet());
        Map<Long, Post> posts = postMapper.selectBatchIds(postIds).stream()
                .collect(Collectors.toMap(Post::getId, p -> p));
        Set<Long> userIds = records.stream().map(Comment::getUserId).collect(Collectors.toSet());
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        List<AdminCommentVO> list = records.stream().map(c -> {
            Post post = posts.get(c.getPostId());
            User author = users.get(c.getUserId());
            return new AdminCommentVO(
                    c.getId(),
                    c.getPostId(),
                    post == null ? "（帖子已删除）" : post.getTitle(),
                    c.getContent(),
                    author == null ? new AuthorVO(c.getUserId(), "已注销用户")
                            : new AuthorVO(author.getId(), author.getNickname()),
                    c.getCreatedAt());
        }).toList();

        return PageVO.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 禁言 / 解禁。
     *
     * @param userId 被操作用户
     * @param req    muted=true 禁言（hours 为空表示永久）；muted=false 解禁
     */
    @Transactional
    public AdminUserVO muteUser(Long userId, MuteReq req) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (userId.equals(CurrentUser.requireId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能对自己禁言");
        }
        if (AccountConst.ROLE_ADMIN.equals(user.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能禁言其他管理员");
        }

        if (Boolean.TRUE.equals(req.muted())) {
            user.setStatus(AccountConst.STATUS_MUTED);
            user.setMuteUntil(req.hours() == null ? null : LocalDateTime.now().plusHours(req.hours()));
        } else {
            user.setStatus(AccountConst.STATUS_NORMAL);
            user.setMuteUntil(null);
        }
        // 解禁和永久禁言都必须显式写入 NULL，避免沿用之前的截止时间。
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId)
                .set(User::getStatus, user.getStatus())
                .set(User::getMuteUntil, user.getMuteUntil()));
        return AdminUserVO.of(user);
    }

    /** 用户列表，支持按用户名/昵称模糊搜索。 */
    public PageVO<AdminUserVO> listUsers(String keyword, long page, long size) {
        long current = Math.max(page, 1);
        long pageSize = size <= 0 ? 20 : Math.min(size, 100);

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getUsername, kw).or().like(User::getNickname, kw));
        }
        wrapper.orderByDesc(User::getId);

        IPage<User> result = userMapper.selectPage(new Page<>(current, pageSize), wrapper);
        List<AdminUserVO> list = result.getRecords().stream().map(AdminUserVO::of).toList();
        return PageVO.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    private long countPosts(Long sectionId) {
        Long count = postMapper.selectCount(
                Wrappers.<Post>lambdaQuery().eq(Post::getSectionId, sectionId));
        return count == null ? 0 : count;
    }

    private void ensureSectionNameAvailable(String name, Long excludeId) {
        LambdaQueryWrapper<Section> wrapper = Wrappers.<Section>lambdaQuery()
                .eq(Section::getName, name);
        if (excludeId != null) {
            wrapper.ne(Section::getId, excludeId);
        }
        Long count = sectionMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "分区名已存在");
        }
    }
}
