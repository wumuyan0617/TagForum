package com.tagforum.backend.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tagforum.backend.common.BizException;
import com.tagforum.backend.common.CurrentUser;
import com.tagforum.backend.common.ErrorCode;
import com.tagforum.backend.dto.AuthorVO;
import com.tagforum.backend.dto.CommentVO;
import com.tagforum.backend.dto.LikeVO;
import com.tagforum.backend.dto.PageVO;
import com.tagforum.backend.dto.ReplyVO;
import com.tagforum.backend.entity.Comment;
import com.tagforum.backend.entity.CommentLike;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.entity.User;
import com.tagforum.backend.mapper.CommentLikeMapper;
import com.tagforum.backend.mapper.CommentMapper;
import com.tagforum.backend.mapper.PostMapper;
import com.tagforum.backend.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 模块④：评论、楼中楼与点赞。
 *
 * <p>性能要点：列表接口固定只查 3 次库（评论、作者、点赞），
 * 楼中楼在内存里按 parentId 分组，不要"每条楼层再查一次回复"（N+1）。
 *
 * <p>计数要点（设计决策 D1）：评论增删时同步维护 {@code t_post.comment_count}，
 * 供 C 的"最热"排序直接使用。
 */
@Service
public class CommentService {

    private final CommentMapper commentMapper;
    private final CommentLikeMapper commentLikeMapper;
    private final PostMapper postMapper;
    private final UserMapper userMapper;

    public CommentService(CommentMapper commentMapper,
                          CommentLikeMapper commentLikeMapper,
                          PostMapper postMapper,
                          UserMapper userMapper) {
        this.commentMapper = commentMapper;
        this.commentLikeMapper = commentLikeMapper;
        this.postMapper = postMapper;
        this.userMapper = userMapper;
    }

    /**
     * 楼层列表：一级楼层按时间正序分页，楼中楼嵌在 replies 里。未登录也能看（liked 恒为 false）。
     *
     * <p>分页说明：{@code total} 是**评论总数（含楼中楼）**，前端拿它显示"评论"数量；
     * 分页按一级楼层切分（楼中楼跟着所属楼层走，不单独翻页）。
     */
    public PageVO<CommentVO> listByPost(Long postId, long page, long size) {
        long current = Math.max(page, 1);
        long pageSize = size <= 0 ? 20 : Math.min(size, 100);

        List<Comment> all = commentMapper.selectList(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getPostId, postId)
                .orderByAsc(Comment::getCreatedAt)
                .orderByAsc(Comment::getId));
        if (all.isEmpty()) {
            return PageVO.of(List.of(), 0, current, pageSize);
        }

        Map<Long, Comment> byId = new HashMap<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> commentIds = new HashSet<>();
        for (Comment c : all) {
            byId.put(c.getId(), c);
            commentIds.add(c.getId());
            if (c.getUserId() != null) {
                userIds.add(c.getUserId());
            }
        }

        Map<Long, User> users = loadUsers(userIds);
        Map<Long, Long> likeCounts = loadLikeCounts(commentIds);
        Set<Long> likedIds = loadLikedIds(commentIds);

        Map<Long, List<Comment>> children = new LinkedHashMap<>();
        for (Comment c : all) {
            if (c.getParentId() != null) {
                children.computeIfAbsent(c.getParentId(), k -> new ArrayList<>()).add(c);
            }
        }

        List<CommentVO> result = new ArrayList<>();
        for (Comment root : all) {
            if (root.getParentId() != null) {
                continue;
            }
            List<ReplyVO> replies = new ArrayList<>();
            for (Comment reply : children.getOrDefault(root.getId(), Collections.emptyList())) {
                Comment to = reply.getReplyToCommentId() == null ? null : byId.get(reply.getReplyToCommentId());
                String replyToNickname = reply.getReplyToCommentId() == null ? null : nickname(users, to);
                replies.add(new ReplyVO(reply.getId(), reply.getPostId(), reply.getContent(),
                        author(users, reply.getUserId()), replyToNickname, reply.getCreatedAt()));
            }
            result.add(new CommentVO(root.getId(), root.getPostId(), root.getContent(),
                    author(users, root.getUserId()),
                    likeCounts.getOrDefault(root.getId(), 0L),
                    likedIds.contains(root.getId()),
                    root.getCreatedAt(),
                    replies));
        }

        long total = all.size();
        int from = (int) Math.min((current - 1) * pageSize, result.size());
        int to = (int) Math.min(from + pageSize, result.size());
        return PageVO.of(result.subList(from, to), total, current, pageSize);
    }

    /** 发表一级楼层。 */
    @Transactional
    public CommentVO create(Long postId, String content) {
        Post post = postMapper.selectForUpdate(postId);
        if (post == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        Comment comment = new Comment();
        comment.setPostId(postId);
        comment.setUserId(CurrentUser.requireId());
        comment.setParentId(null);
        comment.setReplyToCommentId(null);
        comment.setContent(content);
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);

        changeCommentCount(postId, 1);

        return new CommentVO(comment.getId(), postId, comment.getContent(),
                author(Map.of(), comment.getUserId()), 0L, false, comment.getCreatedAt(), List.of());
    }

    /**
     * 回复某条评论 → 楼中楼。
     *
     * <p>{@code commentId} 是路径参数，表示"在哪条楼层下回复"；
     * {@code replyToCommentId} 是可选的具体回复对象（楼中楼里回复某条回复时用）。
     * 无论哪种，写入时 {@code parentId} 始终指向一级楼层，{@code replyToCommentId} 记录被回复者。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReplyVO reply(Long commentId, String content, Long replyToCommentId) {
        Comment floor = requireCommentForWrite(commentId);
        Long rootId = floor.getParentId() == null ? floor.getId() : floor.getParentId();

        Long replyToId = replyToCommentId == null ? commentId : replyToCommentId;
        Comment target = commentMapper.selectById(replyToId);
        if (target == null || !target.getPostId().equals(floor.getPostId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "回复目标不存在或不属于该帖子");
        }
        Long targetRootId = target.getParentId() == null ? target.getId() : target.getParentId();
        if (!targetRootId.equals(rootId)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "回复目标不属于该楼层");
        }

        Comment reply = new Comment();
        reply.setPostId(floor.getPostId());
        reply.setUserId(CurrentUser.requireId());
        reply.setParentId(rootId);
        reply.setReplyToCommentId(target.getId());
        reply.setContent(content);
        reply.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(reply);

        changeCommentCount(floor.getPostId(), 1);

        User targetAuthor = userMapper.selectById(target.getUserId());
        return new ReplyVO(reply.getId(), reply.getPostId(), reply.getContent(),
                author(Map.of(), reply.getUserId()),
                targetAuthor == null ? null : targetAuthor.getNickname(),
                reply.getCreatedAt());
    }

    /**
     * 删除评论。本人或管理员可删。
     * 删一级楼层会连带删除它的全部楼中楼，评论数按实际删除条数扣减。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long commentId) {
        Comment target = requireCommentForWrite(commentId);
        boolean owner = Objects.equals(CurrentUser.requireId(), target.getUserId());
        if (!owner && !CurrentUser.isAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }

        List<Long> toDelete = new ArrayList<>();
        toDelete.add(target.getId());
        if (target.getParentId() == null) {
            List<Comment> replies = commentMapper.selectList(
                    Wrappers.<Comment>lambdaQuery().eq(Comment::getParentId, target.getId()));
            replies.forEach(r -> toDelete.add(r.getId()));
        }

        commentLikeMapper.delete(Wrappers.<CommentLike>lambdaQuery()
                .in(CommentLike::getCommentId, toDelete));
        commentMapper.deleteBatchIds(toDelete);

        changeCommentCount(target.getPostId(), -toDelete.size());
    }

    /** 点赞 / 取消点赞（toggle）。B 前端可直接用返回的 liked 覆盖按钮状态。仅支持一级楼层（契约缺口5）。 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LikeVO toggleLike(Long commentId) {
        Comment comment = requireCommentForWrite(commentId);
        if (comment.getParentId() != null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "楼中楼不支持点赞，请点赞所属楼层");
        }
        Long userId = CurrentUser.requireId();

        CommentLike existing = commentLikeMapper.selectOne(Wrappers.<CommentLike>lambdaQuery()
                .eq(CommentLike::getCommentId, commentId)
                .eq(CommentLike::getUserId, userId));

        boolean liked;
        if (existing == null) {
            CommentLike like = new CommentLike();
            like.setCommentId(commentId);
            like.setUserId(userId);
            like.setCreatedAt(LocalDateTime.now());
            commentLikeMapper.insert(like);
            liked = true;
        } else {
            commentLikeMapper.delete(Wrappers.<CommentLike>lambdaQuery()
                    .eq(CommentLike::getCommentId, commentId)
                    .eq(CommentLike::getUserId, userId));
            liked = false;
        }

        Long count = commentLikeMapper.selectCount(Wrappers.<CommentLike>lambdaQuery()
                .eq(CommentLike::getCommentId, commentId));
        return new LikeVO(liked, count == null ? 0L : count);
    }

    private Comment requireCommentForWrite(Long commentId) {
        Long postId = commentMapper.selectPostId(commentId);
        if (postId == null || postMapper.selectForUpdate(postId) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "评论不存在");
        }
        // 等到与删帖共用的帖子行锁后，重新读取评论的最新状态。
        Comment current = commentMapper.selectById(commentId);
        if (current == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "评论不存在");
        }
        return current;
    }

    /** 维护 t_post.comment_count，负数兜底为 0（防历史脏数据把计数减成负数）。 */
    private void changeCommentCount(Long postId, int delta) {
        postMapper.update(null, Wrappers.<Post>lambdaUpdate()
                .eq(Post::getId, postId)
                .setSql("comment_count = GREATEST(comment_count + (" + delta + "), 0)"));
    }

    private Map<Long, User> loadUsers(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<User> users = userMapper.selectBatchIds(userIds);
        Map<Long, User> map = new HashMap<>();
        users.forEach(u -> map.put(u.getId(), u));
        return map;
    }

    private Map<Long, Long> loadLikeCounts(Set<Long> commentIds) {
        List<CommentLike> likes = commentLikeMapper.selectList(Wrappers.<CommentLike>lambdaQuery()
                .in(CommentLike::getCommentId, commentIds));
        Map<Long, Long> counts = new HashMap<>();
        for (CommentLike like : likes) {
            counts.merge(like.getCommentId(), 1L, Long::sum);
        }
        return counts;
    }

    private Set<Long> loadLikedIds(Set<Long> commentIds) {
        Long userId = CurrentUser.id();
        if (userId == null) {
            return Set.of();
        }
        List<CommentLike> likes = commentLikeMapper.selectList(Wrappers.<CommentLike>lambdaQuery()
                .eq(CommentLike::getUserId, userId)
                .in(CommentLike::getCommentId, commentIds));
        Set<Long> ids = new HashSet<>();
        likes.forEach(l -> ids.add(l.getCommentId()));
        return ids;
    }

    private AuthorVO author(Map<Long, User> users, Long userId) {
        if (userId == null) {
            return null;
        }
        User user = users.get(userId);
        if (user == null) {
            user = userMapper.selectById(userId);
        }
        return user == null ? new AuthorVO(userId, "已注销用户")
                : new AuthorVO(user.getId(), user.getNickname());
    }

    private String nickname(Map<Long, User> users, Comment comment) {
        if (comment == null) {
            return null;
        }
        User user = users.get(comment.getUserId());
        if (user == null) {
            user = userMapper.selectById(comment.getUserId());
        }
        return user == null ? "已注销用户" : user.getNickname();
    }
}
