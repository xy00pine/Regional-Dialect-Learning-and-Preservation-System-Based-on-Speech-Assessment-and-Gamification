-- 为用户例句进度表添加评测分数字段
ALTER TABLE t_user_sentence_progress ADD COLUMN evaluation_score INT DEFAULT NULL COMMENT '语音评测分数' AFTER learned;

-- 创建方言接龙记录表
CREATE TABLE IF NOT EXISTS t_user_solitaire_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    sentence_id BIGINT NOT NULL COMMENT '例句ID',
    dialect VARCHAR(50) NOT NULL COMMENT '方言类型',
    best_score INT DEFAULT 0 COMMENT '最佳分值',
    attempt_count INT DEFAULT 0 COMMENT '尝试次数',
    last_attempt_time DATETIME COMMENT '最后尝试时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_user_sentence_dialect (user_id, sentence_id, dialect),
    INDEX idx_user_id (user_id),
    INDEX idx_sentence_id (sentence_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='方言接龙记录表';
