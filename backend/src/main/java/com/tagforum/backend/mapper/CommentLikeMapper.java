package com.tagforum.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tagforum.backend.entity.CommentLike;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 评论点赞 Mapper。 */
public interface CommentLikeMapper extends BaseMapper<CommentLike> {

    record LikeStats(Long commentId, long likeCount, int liked) {}

    /** 每个有点赞的楼层只返回一行。游客的 userId 为 null，liked 恒为 0。 */
    @Select("""
            <script>
            SELECT comment_id, COUNT(*) AS like_count,
                   MAX(CASE WHEN user_id = #{userId,jdbcType=BIGINT} THEN 1 ELSE 0 END) AS liked
            FROM t_comment_like
            WHERE comment_id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            GROUP BY comment_id
            </script>
            """)
    List<LikeStats> statsByComment(@Param("ids") List<Long> ids, @Param("userId") Long userId);
}
