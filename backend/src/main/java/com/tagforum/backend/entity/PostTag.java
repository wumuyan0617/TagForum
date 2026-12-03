package com.tagforum.backend.entity;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 帖子-标签关联表 t_post_tag（联合主键 post_id + tag_id，无自增 id）。
 * 主要给 C 的标签聚合/检索用；A 在管理端删帖时负责清掉这里的关联行。
 */
@TableName("t_post_tag")
public class PostTag {

    private Long postId;

    private Long tagId;

    public Long getPostId() {
        return postId;
    }

    public void setPostId(Long postId) {
        this.postId = postId;
    }

    public Long getTagId() {
        return tagId;
    }

    public void setTagId(Long tagId) {
        this.tagId = tagId;
    }
}
