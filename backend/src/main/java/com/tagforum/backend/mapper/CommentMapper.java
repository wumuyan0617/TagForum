package com.tagforum.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tagforum.backend.entity.Comment;
import org.apache.ibatis.annotations.Select;

/** 评论表 Mapper。 */
public interface CommentMapper extends BaseMapper<Comment> {

    @Select("SELECT post_id FROM t_comment WHERE id = #{id}")
    Long selectPostId(Long id);
}
