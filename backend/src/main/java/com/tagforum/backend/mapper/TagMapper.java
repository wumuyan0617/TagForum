package com.tagforum.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tagforum.backend.dto.TagVO;
import com.tagforum.backend.entity.Tag;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 标签表 Mapper。 */
public interface TagMapper extends BaseMapper<Tag> {

    @Insert("""
            INSERT INTO t_tag (name) VALUES (#{name})
            ON DUPLICATE KEY UPDATE id = id
            """)
    void insertIfNew(String name);

    @Select("SELECT id FROM t_tag WHERE name = #{name} FOR UPDATE")
    Long selectIdByNameForUpdate(String name);

    @Select("""
            SELECT t.id, t.name, counts.post_count
            FROM (
                SELECT tag_id, COUNT(*) AS post_count
                FROM t_post_tag
                GROUP BY tag_id
            ) counts
            JOIN t_tag t ON t.id = counts.tag_id
            ORDER BY counts.post_count DESC, t.id ASC
            LIMIT 10
            """)
    List<TagVO> selectHot();
}
