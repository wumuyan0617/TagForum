package com.tagforum.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tagforum.backend.entity.Post;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/** 帖子表 Mapper（业务接口 C 用；A 用于评论计数与管理端删帖）。 */
public interface PostMapper extends BaseMapper<Post> {

    @Select("SELECT * FROM t_post WHERE id = #{id} FOR UPDATE")
    Post selectForUpdate(Long id);

    @Update("UPDATE t_post SET view_count = view_count + 1, updated_at = updated_at WHERE id = #{id}")
    int incrementViewCount(Long id);

    @Select("""
            <script>
            SELECT p.id, p.title, p.user_id, u.nickname, p.section_id, s.name AS section_name,
                   p.comment_count, p.view_count, p.created_at,
            <choose>
                <when test="includeBody">p.content, p.updated_at</when>
                <otherwise>NULL AS content, NULL AS updated_at</otherwise>
            </choose>
            FROM t_post p
            LEFT JOIN t_user u ON u.id = p.user_id
            LEFT JOIN t_section s ON s.id = p.section_id
            WHERE p.id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<PostReadRow> selectReadRows(@Param("ids") List<Long> ids, @Param("includeBody") boolean includeBody);
}
