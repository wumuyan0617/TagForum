package com.tagforum.backend.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tagforum.backend.common.BizException;
import com.tagforum.backend.common.CurrentUser;
import com.tagforum.backend.common.ErrorCode;
import com.tagforum.backend.dto.AuthorVO;
import com.tagforum.backend.dto.CommentVO;
import com.tagforum.backend.dto.CommentPageVO;
import com.tagforum.backend.dto.LikeVO;
import com.tagforum.backend.dto.ReplyVO;
import com.tagforum.backend.entity.Comment;
import com.tagforum.backend.entity.CommentLike;
import com.tagforum.backend.entity.Post;
import com.tagforum.backend.entity.User;
import com.tagforum.backend.mapper.CommentLikeMapper;
import com.tagforum.backend.mapper.CommentLikeMapper.LikeStats;
import com.tagforum.backend.mapper.CommentMapper;
import com.tagforum.backend.mapper.PostMapper;
import com.tagforum.backend.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 模块④：评论、楼中楼与点赞。
 *
 * <p>先分页查询一级楼层，再按当前页批量加载回复、作者和点赞统计。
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

    /** 一级楼层按时间正序分页，楼中楼跟随所属楼层。 */
    @Transactional(readOnly = true)
    public CommentPageVO listByPost(Long postId, long page, long size) {
        long current = Math.max(page, 1);
        long pageSize = size <= 0 ? 20 : Math.min(size, 100);
        long total = commentMapper.selectCount(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getPostId, postId));
        if (total == 0) {
            return new CommentPageVO(List.of(), 0, 0, current, pageSize);
        }

        Page<Comment> roots = commentMapper.selectPage(new Page<>(current, pageSize),
                Wrappers.<Comment>lambdaQuery()
                        .eq(Comment::getPostId, postId)
                        .isNull(Comment::getParentId)
                        .orderByAsc(Comment::getCreatedAt, Comment::getId));
        if (roots.getRecords().isEmpty()) {
            return new CommentPageVO(List.of(), total, roots.getTotal(), current, pageSize);
        }

        List<Long> rootIds = roots.getRecords().stream().map(Comment::getId).toList();
        List<Comment> replies = commentMapper.selectList(Wrappers.<Comment>lambdaQuery()
                .in(Comment::getParentId, rootIds)
                .orderByAsc(Comment::getCreatedAt, Comment::getId));

        Map<Long, Long> authorIds = new HashMap<>();
        roots.getRecords().forEach(c -> authorIds.put(c.getId(), c.getUserId()));
        replies.forEach(c -> authorIds.put(c.getId(), c.getUserId()));
        Map<Long, AuthorVO> authors = new HashMap<>();
        userMapper.selectList(Wrappers.<User>lambdaQuery()
                .select(User::getId, User::getNickname)
                .in(User::getId, new HashSet<>(authorIds.values())))
                .forEach(user -> authors.put(user.getId(), new AuthorVO(user.getId(), user.getNickname())));

        Map<Long, List<ReplyVO>> children = new HashMap<>();
        for (Comment reply : replies) {
            Long to = authorIds.get(reply.getReplyToCommentId());
            children.computeIfAbsent(reply.getParentId(), k -> new ArrayList<>())
                    .add(new ReplyVO(reply.getId(), postId, reply.getContent(),
                            author(authors, reply.getUserId()),
                            to == null ? null : author(authors, to).nickname(), reply.getCreatedAt()));
        }

        Map<Long, LikeStats> stats = new HashMap<>();
        commentLikeMapper.statsByComment(rootIds, CurrentUser.id())
                .forEach(row -> stats.put(row.commentId(), row));
        List<CommentVO> result = new ArrayList<>();
        for (Comment root : roots.getRecords()) {
            LikeStats likes = stats.get(root.getId());
            result.add(new CommentVO(root.getId(), postId, root.getContent(),
                    author(authors, root.getUserId()), likes == null ? 0L : likes.likeCount(),
                    likes != null && likes.liked() == 1, root.getCreatedAt(),
                    children.getOrDefault(root.getId(), List.of())));
        }
        return new CommentPageVO(result, total, roots.getTotal(), current, pageSize);
    }

    private AuthorVO author(Map<Long, AuthorVO> authors, Long id) {
        return authors.computeIfAbsent(id, key -> new AuthorVO(key, "已注销用户"));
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
                new AuthorVO(comment.getUserId(), CurrentUser.get().getNickname()),
                0L, false, comment.getCreatedAt(), List.of());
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
                new AuthorVO(reply.getUserId(), CurrentUser.get().getNickname()),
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
}
