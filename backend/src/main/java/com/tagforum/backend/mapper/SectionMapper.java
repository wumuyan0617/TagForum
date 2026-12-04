package com.tagforum.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tagforum.backend.dto.SectionVO;
import com.tagforum.backend.entity.Section;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 分区表 Mapper（读接口 C 用，写接口 A 用）。 */
public interface SectionMapper extends BaseMapper<Section> {

    @Select("SELECT id FROM t_section WHERE id = #{id} FOR UPDATE")
    Long lockById(Long id);

    @Select("""
            SELECT s.id, s.name, COALESCE(s.description, '') AS description, s.sort_order,
                   (SELECT COUNT(*) FROM t_post p WHERE p.section_id = s.id) AS post_count
            FROM t_section s
            ORDER BY s.sort_order, s.id
            """)
    List<SectionVO> selectPublicSections();
}
