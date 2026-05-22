package com.dialect;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.jdbc.core.JdbcTemplate;

@Slf4j
@SpringBootApplication
@MapperScan("com.dialect.mapper")
public class DialectApplication implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public DialectApplication(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public static void main(String[] args) {
        SpringApplication.run(DialectApplication.class, args);
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute(
                "ALTER TABLE t_user_sentence_progress " +
                "ADD UNIQUE INDEX uk_user_sentence_dialect (user_id, sentence_id, dialect, variant)"
            );
            log.info("唯一索引 uk_user_sentence_dialect 创建成功");
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("Duplicate")) {
                log.info("唯一索引 uk_user_sentence_dialect 已存在，跳过创建");
            } else {
                log.warn("创建唯一索引 uk_user_sentence_dialect 失败: {}", e.getMessage());
            }
        }
    }
}
