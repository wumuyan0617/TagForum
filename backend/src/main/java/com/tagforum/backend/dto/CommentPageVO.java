package com.tagforum.backend.dto;

import java.util.List;

/** total 含楼中楼，rootTotal 仅统计参与分页的一级楼层。 */
public record CommentPageVO(List<CommentVO> list, long total, long rootTotal, long page, long size) {
}
