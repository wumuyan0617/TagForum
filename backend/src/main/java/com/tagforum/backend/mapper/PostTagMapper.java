package com.tagforum.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tagforum.backend.entity.PostTag;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/** 帖子-标签关联 Mapper。 */
public interface PostTagMapper extends BaseMapper<PostTag> {

    @Select("""
            <script>
            SELECT pt.post_id, pt.tag_id, t.name
            FROM t_post_tag pt
            JOIN t_tag t ON t.id = pt.tag_id
            WHERE pt.post_id IN
            <foreach collection="postIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY pt.post_id, pt.tag_id
            </script>
            """)
    List<PostTagReadRow> selectTagsForPosts(@Param("postIds") List<Long> postIds);

    @Insert("""
            <script>
            INSERT INTO t_post_tag (post_id, tag_id) VALUES
            <foreach collection="tagIds" item="tagId" separator=",">(#{postId}, #{tagId})</foreach>
            </script>
            """)
    void insertForPost(@Param("postId") Long postId, @Param("tagIds") Collection<Long> tagIds);
}
