-- =============================================
-- 方言轻学堂 V2 迁移脚本
-- 新增: 难度分级 + 手机号字段
-- 执行方式: mysql -u root -p dialect_learn < V2__add_difficulty_and_phone.sql
-- 特点: 幂等安全，列已存在时跳过，不会报错
-- 前置: 需先执行 upgrade_variant_achievement.sql
-- =============================================

SET NAMES utf8mb4;
USE dialect_learn;

-- 1. 例句表新增 difficulty 字段
DROP PROCEDURE IF EXISTS _v2_add_sentence_difficulty;
DELIMITER //
CREATE PROCEDURE _v2_add_sentence_difficulty()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_dialect_sentence' AND COLUMN_NAME = 'difficulty'
  ) THEN
    IF EXISTS (
      SELECT 1 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_dialect_sentence' AND COLUMN_NAME = 'ipa_text'
    ) THEN
      ALTER TABLE `t_dialect_sentence` ADD COLUMN `difficulty` INT DEFAULT 1 COMMENT '难度等级1-5' AFTER `ipa_text`;
    ELSE
      ALTER TABLE `t_dialect_sentence` ADD COLUMN `difficulty` INT DEFAULT 1 COMMENT '难度等级1-5' AFTER `video_url`;
    END IF;
  END IF;
END //
DELIMITER ;
CALL _v2_add_sentence_difficulty();
DROP PROCEDURE IF EXISTS _v2_add_sentence_difficulty;

-- 2. 关卡表新增 difficulty 字段
DROP PROCEDURE IF EXISTS _v2_add_level_difficulty;
DELIMITER //
CREATE PROCEDURE _v2_add_level_difficulty()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_dialect_lesson_level' AND COLUMN_NAME = 'difficulty'
  ) THEN
    IF EXISTS (
      SELECT 1 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_dialect_lesson_level' AND COLUMN_NAME = 'unlock_coin'
    ) THEN
      ALTER TABLE `t_dialect_lesson_level` ADD COLUMN `difficulty` INT DEFAULT 1 COMMENT '难度等级1-5' AFTER `unlock_coin`;
    ELSE
      ALTER TABLE `t_dialect_lesson_level` ADD COLUMN `difficulty` INT DEFAULT 1 COMMENT '难度等级1-5';
    END IF;
  END IF;
END //
DELIMITER ;
CALL _v2_add_level_difficulty();
DROP PROCEDURE IF EXISTS _v2_add_level_difficulty;

-- 3. 用户表新增 phone 字段
DROP PROCEDURE IF EXISTS _v2_add_user_phone;
DELIMITER //
CREATE PROCEDURE _v2_add_user_phone()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_user' AND COLUMN_NAME = 'phone'
  ) THEN
    IF EXISTS (
      SELECT 1 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_user' AND COLUMN_NAME = 'open_id'
    ) THEN
      ALTER TABLE `t_user` ADD COLUMN `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号' AFTER `open_id`;
    ELSE
      ALTER TABLE `t_user` ADD COLUMN `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号';
    END IF;
  END IF;
END //
DELIMITER ;
CALL _v2_add_user_phone();
DROP PROCEDURE IF EXISTS _v2_add_user_phone;

-- 4. 创建索引（已存在时跳过）
DROP PROCEDURE IF EXISTS _v2_add_indexes;
DELIMITER //
CREATE PROCEDURE _v2_add_indexes()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_dialect_sentence' AND INDEX_NAME = 'idx_sentence_difficulty'
  ) THEN
    CREATE INDEX idx_sentence_difficulty ON t_dialect_sentence(difficulty);
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_dialect_lesson_level' AND INDEX_NAME = 'idx_level_difficulty'
  ) THEN
    CREATE INDEX idx_level_difficulty ON t_dialect_lesson_level(difficulty);
  END IF;
END //
DELIMITER ;
CALL _v2_add_indexes();
DROP PROCEDURE IF EXISTS _v2_add_indexes;

SELECT 'V2 迁移完成：difficulty + phone 字段已添加' AS message;
