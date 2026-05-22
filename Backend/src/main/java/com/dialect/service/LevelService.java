package com.dialect.service;

import com.dialect.dto.LevelVO;
import com.dialect.entity.DialectLessonLevel;

import java.util.List;

/** 关卡业务接口 */
public interface LevelService {

    /** 查询关卡列表；若传 userId 则附带解锁/通过状态与最佳分；若传 dialect 则只返回该方言关卡 */
    List<LevelVO> listLevels(Long userId, String dialect, Integer difficulty);

    DialectLessonLevel getById(Long levelId);
}
