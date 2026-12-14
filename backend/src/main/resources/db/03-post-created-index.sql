-- 全站最新列表按 created_at DESC, id DESC 分页。
-- InnoDB 二级索引包含主键 id，按倒序扫描即可取得有序的帖子 ID。
CREATE INDEX idx_post_created ON t_post (created_at);
