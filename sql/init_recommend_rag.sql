-- ==========================================
-- 推荐算法 + RAG 新增表结构
-- ==========================================

-- 用户行为记录表（用于推荐算法）
CREATE TABLE IF NOT EXISTS user_behavior (
    id INT AUTO_INCREMENT PRIMARY KEY COMMENT '记录ID',
    user_id VARCHAR(15) NOT NULL COMMENT '用户ID',
    music_id VARCHAR(12) NOT NULL COMMENT '音乐ID',
    action_type INT NOT NULL COMMENT '行为类型 0:播放 1:点赞 2:收藏 3:创作',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_user_id (user_id),
    INDEX idx_music_id (music_id),
    INDEX idx_action_type (action_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户行为记录';

-- 音乐知识库表（用于RAG检索增强）
CREATE TABLE IF NOT EXISTS music_knowledge (
    id INT AUTO_INCREMENT PRIMARY KEY COMMENT '知识ID',
    title VARCHAR(200) NOT NULL COMMENT '知识标题',
    content TEXT NOT NULL COMMENT '知识内容',
    category VARCHAR(50) DEFAULT NULL COMMENT '分类: music_theory/style/arrangement/emotion',
    tags VARCHAR(500) DEFAULT NULL COMMENT '标签，逗号分隔',
    embedding MEDIUMTEXT DEFAULT NULL COMMENT '向量（JSON数组格式存储）',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='音乐知识库';
