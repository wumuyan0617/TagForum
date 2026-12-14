-- =====================================================================
-- TagForum 种子数据（成员 C 维护，对应 docs/database-design.md 的种子数据一节）
-- 执行顺序：01-schema.sql → 本文件
-- 管理员账号不在这里：由后端启动时自动创建，见 AdminAccountInitializer
-- （默认 admin / admin123，演示前请改密码）
-- =====================================================================

SET NAMES utf8mb4;

-- 3 个示例分区
INSERT INTO t_section (name, description, sort_order) VALUES
    ('技术', '编程、软硬件与技术话题', 1),
    ('游戏', '游戏讨论与攻略', 2),
    ('生活', '日常与兴趣分享', 3);

-- 若干热门标签
INSERT INTO t_tag (name) VALUES
    ('新手求助'),
    ('经验分享'),
    ('资源推荐');
