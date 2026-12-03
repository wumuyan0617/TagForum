package com.tagforum.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tagforum.backend.entity.Post;

/** 帖子表 Mapper（业务接口 C 用；A 用于评论计数与管理端删帖）。 */
public interface PostMapper extends BaseMapper<Post> {
}
