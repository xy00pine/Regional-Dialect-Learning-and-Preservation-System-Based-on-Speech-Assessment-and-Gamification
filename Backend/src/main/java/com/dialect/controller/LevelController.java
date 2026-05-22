package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.dto.LevelVO;
import com.dialect.service.LevelService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 学习关卡接口
 */
@RestController
@RequestMapping("/level")
@RequiredArgsConstructor
public class LevelController {

    private final LevelService levelService;

    /**
     * 查询学习关卡列表
     * 若传 userId，则附带该用户各关卡的 bestScore、passed、unlocked
     * 若传 dialect，则只返回该方言关卡（wusu/sichuan/henan/beijing），不传默认返回全部
     *
     * @param userId  用户 ID，可选
     * @param dialect 方言标识，可选
     */
    @GetMapping("/list")
    public Result<List<LevelVO>> list(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String dialect,
            @RequestParam(required = false) Integer difficulty
    ) {
        List<LevelVO> list = levelService.listLevels(userId, dialect, difficulty);
        return Result.ok(list);
    }
}
