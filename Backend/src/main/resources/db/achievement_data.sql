CREATE TABLE IF NOT EXISTS `t_achievement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `code` VARCHAR(50) NOT NULL COMMENT '成就代码',
  `name` VARCHAR(100) NOT NULL COMMENT '成就名称',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '成就描述',
  `condition_type` VARCHAR(50) NOT NULL COMMENT '条件类型',
  `condition_value` INT NOT NULL DEFAULT 0 COMMENT '条件阈值',
  `icon_url` VARCHAR(255) DEFAULT NULL COMMENT '成就图标URL',
  `coin_reward` INT DEFAULT 0 COMMENT '解锁奖励方言币',
  `sort_order` INT DEFAULT 0 COMMENT '排序权重',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_condition_type` (`condition_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成就定义表';

CREATE TABLE IF NOT EXISTS `t_user_achievement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `achievement_id` BIGINT NOT NULL COMMENT '成就ID',
  `unlocked` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已解锁',
  `unlocked_at` DATETIME DEFAULT NULL COMMENT '解锁时间',
  `progress` INT DEFAULT 0 COMMENT '当前进度',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_achievement` (`user_id`, `achievement_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户成就表';

DELETE FROM t_user_achievement;
DELETE FROM t_achievement;

INSERT INTO `t_achievement` (`code`, `name`, `description`, `condition_type`, `condition_value`, `coin_reward`, `sort_order`) VALUES
('first_learn', '初出茅庐', '完成第一次发音评测', 'score_count', 1, 5, 1),
('practice_10', '勤学苦练', '累计完成10次发音评测', 'score_count', 10, 10, 2),
('practice_50', '百折不挠', '累计完成50次发音评测', 'score_count', 50, 20, 3),
('score_80', '小有所成', '单次评测得分达到80分', 'score_high', 80, 10, 4),
('score_95', '发音高手', '单次评测得分达到95分', 'score_high', 95, 20, 5),
('score_100', '完美发音', '获得100分满分', 'score_high', 100, 50, 6),
('variant_1', '方言探索者', '学习1种方言变体', 'variant_collect', 1, 5, 7),
('variant_3', '方言收藏家', '学习3种不同方言变体', 'variant_collect', 3, 15, 8),
('variant_5', '方言大师', '学习5种不同方言变体', 'variant_collect', 5, 30, 9),
('streak_3', '初露锋芒', '连续学习3天', 'streak_days', 3, 10, 10),
('streak_7', '坚持不懈', '连续学习7天', 'streak_days', 7, 20, 11),
('streak_30', '学习达人', '连续学习30天', 'streak_days', 30, 50, 12);
