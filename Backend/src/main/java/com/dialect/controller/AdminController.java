package com.dialect.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dialect.common.Result;
import com.dialect.entity.*;
import com.dialect.mapper.*;
import com.dialect.service.impl.CosAudioServiceImpl;
import com.dialect.entity.AudioTemplate;
import com.dialect.entity.DialectVideo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final DialectSentenceMapper sentenceMapper;
    private final QuizMapper quizMapper;
    private final DialectCultureMapper cultureMapper;
    private final TemplateMapper templateMapper;
    private final AudioTemplateMapper audioTemplateMapper;
    private final DialectVideoMapper dialectVideoMapper;
    private final DialectConfigMapper dialectConfigMapper;
    private final DialectVariantMapper dialectVariantMapper;
    private final DailyTaskMapper dailyTaskMapper;
    private final AchievementMapper achievementMapper;
    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final CosAudioServiceImpl cosAudioService;

    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    @Value("${admin.username:admin}")
    private String adminUsername;

    @Value("${admin.password:admin123}")
    private String adminPassword;

    @GetMapping("")
    public String adminIndex() {
        return "<!DOCTYPE html><html><head><meta charset='UTF-8'></head><body><script>window.location.href='/api/admin/index.html';</script></body></html>";
    }

    @GetMapping("/login")
    public String loginPage() {
        return "<!DOCTYPE html><html lang='zh-CN'><head><meta charset='UTF-8'>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1.0'>"
            + "<title>管理后台 - 登录</title>"
            + "<style>"
            + "*{margin:0;padding:0;box-sizing:border-box}"
            + "body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif;background:linear-gradient(135deg,#667eea 0%,#764ba2 100%);min-height:100vh;display:flex;align-items:center;justify-content:center}"
            + ".login-card{background:#fff;border-radius:12px;padding:40px;width:380px;box-shadow:0 8px 32px rgba(0,0,0,.15)}"
            + ".login-card h1{text-align:center;font-size:22px;margin-bottom:8px;color:#333}"
            + ".login-card .subtitle{text-align:center;font-size:13px;color:#999;margin-bottom:28px}"
            + ".form-group{margin-bottom:18px}"
            + ".form-group label{display:block;font-size:13px;font-weight:500;margin-bottom:6px;color:#555}"
            + ".form-group input{width:100%;padding:10px 12px;border:1px solid #d9d9d9;border-radius:6px;font-size:14px;outline:none;transition:border-color .2s}"
            + ".form-group input:focus{border-color:#667eea;box-shadow:0 0 0 2px rgba(102,126,234,.2)}"
            + ".login-btn{width:100%;padding:11px;background:linear-gradient(135deg,#667eea 0%,#764ba2 100%);color:#fff;border:none;border-radius:6px;font-size:15px;font-weight:600;cursor:pointer;transition:opacity .2s}"
            + ".login-btn:hover{opacity:.9}"
            + ".login-btn:disabled{opacity:.6;cursor:not-allowed}"
            + ".error-msg{color:#ff4d4f;font-size:13px;text-align:center;margin-top:12px;display:none}"
            + ".logo{text-align:center;font-size:36px;margin-bottom:12px}"
            + "</style></head><body>"
            + "<div class='login-card'>"
            + "<div class='logo'>🏛️</div>"
            + "<h1>方言轻学堂</h1>"
            + "<div class='subtitle'>管理后台登录</div>"
            + "<form id='loginForm' onsubmit='return doLogin(event)'>"
            + "<div class='form-group'><label>账号</label><input type='text' id='username' placeholder='请输入管理员账号' autocomplete='username' required></div>"
            + "<div class='form-group'><label>密码</label><input type='password' id='password' placeholder='请输入密码' autocomplete='current-password' required></div>"
            + "<button type='submit' class='login-btn' id='loginBtn'>登 录</button>"
            + "<div class='error-msg' id='errorMsg'></div>"
            + "</form></div>"
            + "<script>"
            + "async function doLogin(e){"
            + "e.preventDefault();"
            + "const btn=document.getElementById('loginBtn');"
            + "const errEl=document.getElementById('errorMsg');"
            + "btn.disabled=true;btn.textContent='登录中...';errEl.style.display='none';"
            + "try{"
            + "const formData=new URLSearchParams();"
            + "formData.append('username',document.getElementById('username').value);"
            + "formData.append('password',document.getElementById('password').value);"
            + "const res=await fetch('/api/admin/do-login',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:formData});"
            + "const data=await res.json();"
            + "if(data.code===200){window.location.href='/api/admin';}"
            + "else{errEl.textContent=data.message||'登录失败';errEl.style.display='block';}"
            + "}catch(ex){errEl.textContent='网络错误';errEl.style.display='block';}"
            + "finally{btn.disabled=false;btn.textContent='登 录';}"
            + "return false;}"
            + "</script></body></html>";
    }

    @PostMapping("/do-login")
    public Result<?> doLogin(@RequestParam String username, @RequestParam String password, HttpSession session) {
        if (adminUsername.equals(username) && adminPassword.equals(password)) {
            session.setAttribute("adminLoggedIn", true);
            session.setMaxInactiveInterval(3600);
            return Result.ok(Map.of("message", "登录成功"));
        }
        return Result.fail("账号或密码错误");
    }

    @PostMapping("/logout")
    public Result<?> logout(HttpSession session) {
        session.invalidate();
        return Result.ok(Map.of("message", "已退出登录"));
    }

    @GetMapping("/sentence/list")
    public Result<?> listSentences(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String dialect) {
        LambdaQueryWrapper<DialectSentence> wrapper = new LambdaQueryWrapper<>();
        if (dialect != null && !dialect.isEmpty()) {
            wrapper.eq(DialectSentence::getDialect, dialect);
        }
        wrapper.orderByDesc(DialectSentence::getId);
        Page<DialectSentence> result = sentenceMapper.selectPage(new Page<>(page, size), wrapper);
        return Result.ok(Map.of("list", result.getRecords(), "total", result.getTotal()));
    }

    @PostMapping("/sentence/add")
    public Result<?> addSentence(@RequestBody DialectSentence sentence) {
        sentence.setCreateTime(LocalDateTime.now());
        sentenceMapper.insert(sentence);
        return Result.ok(Map.of("id", sentence.getId()));
    }

    @PostMapping("/sentence/update")
    public Result<?> updateSentence(@RequestBody DialectSentence sentence) {
        sentence.setUpdateTime(LocalDateTime.now());
        sentenceMapper.updateById(sentence);
        return Result.ok();
    }

    @PostMapping("/sentence/delete")
    public Result<?> deleteSentence(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        sentenceMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/quiz/list")
    public Result<?> listQuizzes(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String type) {
        LambdaQueryWrapper<Quiz> wrapper = new LambdaQueryWrapper<>();
        if (type != null && !type.isEmpty()) {
            wrapper.eq(Quiz::getLevelType, type);
        }
        wrapper.orderByDesc(Quiz::getId);
        Page<Quiz> result = quizMapper.selectPage(new Page<>(page, size), wrapper);
        return Result.ok(Map.of("list", result.getRecords(), "total", result.getTotal()));
    }

    @PostMapping("/quiz/add")
    public Result<?> addQuiz(@RequestBody Quiz quiz) {
        quizMapper.insert(quiz);
        return Result.ok(Map.of("id", quiz.getId()));
    }

    @PostMapping("/quiz/update")
    public Result<?> updateQuiz(@RequestBody Quiz quiz) {
        quizMapper.updateById(quiz);
        return Result.ok();
    }

    @PostMapping("/quiz/delete")
    public Result<?> deleteQuiz(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        quizMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/culture/list")
    public Result<?> listCultures(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<DialectCulture> result = cultureMapper.selectPage(
            new Page<>(page, size),
            new LambdaQueryWrapper<DialectCulture>().orderByDesc(DialectCulture::getId)
        );
        return Result.ok(Map.of("list", result.getRecords(), "total", result.getTotal()));
    }

    @PostMapping("/culture/add")
    public Result<?> addCulture(@RequestBody DialectCulture culture) {
        cultureMapper.insert(culture);
        return Result.ok(Map.of("id", culture.getId()));
    }

    @PostMapping("/culture/update")
    public Result<?> updateCulture(@RequestBody DialectCulture culture) {
        cultureMapper.updateById(culture);
        return Result.ok();
    }

    @PostMapping("/culture/delete")
    public Result<?> deleteCulture(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        cultureMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/template/list")
    public Result<?> listTemplates(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<Template> result = templateMapper.selectPage(
            new Page<>(page, size),
            new LambdaQueryWrapper<Template>().orderByDesc(Template::getId)
        );
        return Result.ok(Map.of("list", result.getRecords(), "total", result.getTotal()));
    }

    @PostMapping("/template/add")
    public Result<?> addTemplate(@RequestBody Template template) {
        templateMapper.insert(template);
        return Result.ok(Map.of("id", template.getId()));
    }

    @PostMapping("/template/update")
    public Result<?> updateTemplate(@RequestBody Template template) {
        templateMapper.updateById(template);
        return Result.ok();
    }

    @PostMapping("/template/delete")
    public Result<?> deleteTemplate(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        templateMapper.deleteById(id);
        return Result.ok();
    }

    // ======== 音频模板管理 (t_audio_template) ========

    @GetMapping("/audio-template/list")
    public Result<?> listAudioTemplates(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String dialect) {
        LambdaQueryWrapper<AudioTemplate> wrapper = new LambdaQueryWrapper<>();
        if (dialect != null && !dialect.isEmpty()) {
            wrapper.eq(AudioTemplate::getDialect, dialect);
        }
        wrapper.orderByDesc(AudioTemplate::getId);
        Page<AudioTemplate> result = audioTemplateMapper.selectPage(new Page<>(page, size), wrapper);
        return Result.ok(Map.of("list", result.getRecords(), "total", result.getTotal()));
    }

    @PostMapping("/audio-template/add")
    public Result<?> addAudioTemplate(@RequestBody AudioTemplate template) {
        template.setCreatedAt(LocalDateTime.now());
        audioTemplateMapper.insert(template);
        return Result.ok(Map.of("id", template.getId()));
    }

    @PostMapping("/audio-template/update")
    public Result<?> updateAudioTemplate(@RequestBody AudioTemplate template) {
        template.setUpdatedAt(LocalDateTime.now());
        audioTemplateMapper.updateById(template);
        return Result.ok();
    }

    @PostMapping("/audio-template/delete")
    public Result<?> deleteAudioTemplate(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        audioTemplateMapper.deleteById(id);
        return Result.ok();
    }

    // ======== 视频管理 (t_dialect_video) ========

    @GetMapping("/video/list")
    public Result<?> listVideos(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String dialect) {
        LambdaQueryWrapper<DialectVideo> wrapper = new LambdaQueryWrapper<>();
        if (dialect != null && !dialect.isEmpty()) {
            wrapper.eq(DialectVideo::getDialect, dialect);
        }
        wrapper.orderByDesc(DialectVideo::getId);
        Page<DialectVideo> result = dialectVideoMapper.selectPage(new Page<>(page, size), wrapper);
        return Result.ok(Map.of("list", result.getRecords(), "total", result.getTotal()));
    }

    @PostMapping("/video/add")
    public Result<?> addVideo(@RequestBody DialectVideo video) {
        video.setCreateTime(LocalDateTime.now());
        dialectVideoMapper.insert(video);
        return Result.ok(Map.of("id", video.getId()));
    }

    @PostMapping("/video/update")
    public Result<?> updateVideo(@RequestBody DialectVideo video) {
        video.setUpdateTime(LocalDateTime.now());
        dialectVideoMapper.updateById(video);
        return Result.ok();
    }

    @PostMapping("/video/delete")
    public Result<?> deleteVideo(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        dialectVideoMapper.deleteById(id);
        return Result.ok();
    }

    // ======== 方言配置管理 (t_dialect_config) ========

    @GetMapping("/dialect/list")
    public Result<?> listDialects() {
        return Result.ok(dialectConfigMapper.selectList(
            new LambdaQueryWrapper<DialectConfig>().orderByAsc(DialectConfig::getSortOrder)
        ));
    }

    @GetMapping("/dialect/active-codes")
    public Result<?> activeDialectCodes() {
        List<DialectConfig> list = dialectConfigMapper.selectList(
            new LambdaQueryWrapper<DialectConfig>().eq(DialectConfig::getIsActive, 1)
        );
        return Result.ok(list.stream().map(DialectConfig::getDialectCode).collect(Collectors.toList()));
    }

    @PostMapping("/dialect/add")
    public Result<?> addDialect(@RequestBody DialectConfig dialect) {
        dialect.setCreateTime(LocalDateTime.now());
        dialectConfigMapper.insert(dialect);
        return Result.ok(Map.of("id", dialect.getId()));
    }

    @PostMapping("/dialect/update")
    public Result<?> updateDialect(@RequestBody DialectConfig dialect) {
        dialect.setUpdateTime(LocalDateTime.now());
        dialectConfigMapper.updateById(dialect);
        return Result.ok();
    }

    @PostMapping("/dialect/delete")
    public Result<?> deleteDialect(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        dialectConfigMapper.deleteById(id);
        return Result.ok();
    }

    // ======== 方言变体管理 (t_dialect_variant) ========

    @GetMapping("/variant-config/list")
    public Result<?> listVariantConfigs(@RequestParam(required = false) String dialectCode) {
        LambdaQueryWrapper<DialectVariant> wrapper = new LambdaQueryWrapper<>();
        if (dialectCode != null && !dialectCode.isEmpty()) {
            wrapper.eq(DialectVariant::getDialectCode, dialectCode);
        }
        wrapper.orderByAsc(DialectVariant::getDialectCode, DialectVariant::getSortOrder);
        return Result.ok(dialectVariantMapper.selectList(wrapper));
    }

    @GetMapping("/variant-config/by-dialect")
    public Result<?> variantsByDialect(@RequestParam String dialectCode) {
        List<DialectVariant> list = dialectVariantMapper.selectList(
            new LambdaQueryWrapper<DialectVariant>()
                .eq(DialectVariant::getDialectCode, dialectCode)
                .eq(DialectVariant::getIsActive, 1)
                .orderByAsc(DialectVariant::getSortOrder)
        );
        return Result.ok(list.stream().map(v -> Map.of(
            "code", v.getVariantCode(),
            "name", v.getVariantName() != null ? v.getVariantName() : v.getVariantCode()
        )).collect(Collectors.toList()));
    }

    @PostMapping("/variant-config/add")
    public Result<?> addVariantConfig(@RequestBody DialectVariant variant) {
        variant.setCreateTime(LocalDateTime.now());
        dialectVariantMapper.insert(variant);
        return Result.ok(Map.of("id", variant.getId()));
    }

    @PostMapping("/variant-config/update")
    public Result<?> updateVariantConfig(@RequestBody DialectVariant variant) {
        variant.setUpdateTime(LocalDateTime.now());
        dialectVariantMapper.updateById(variant);
        return Result.ok();
    }

    @PostMapping("/variant-config/delete")
    public Result<?> deleteVariantConfig(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        dialectVariantMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/daily-task/list")
    public Result<?> listDailyTasks() {
        return Result.ok(dailyTaskMapper.selectList(
            new LambdaQueryWrapper<DailyTask>().orderByAsc(DailyTask::getSortOrder)
        ));
    }

    @PostMapping("/daily-task/add")
    public Result<?> addDailyTask(@RequestBody DailyTask task) {
        dailyTaskMapper.insert(task);
        return Result.ok(Map.of("id", task.getId()));
    }

    @PostMapping("/daily-task/update")
    public Result<?> updateDailyTask(@RequestBody DailyTask task) {
        dailyTaskMapper.updateById(task);
        return Result.ok();
    }

    @GetMapping("/achievement/list")
    public Result<?> listAchievements(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<Achievement> result = achievementMapper.selectPage(
            new Page<>(page, size),
            new LambdaQueryWrapper<Achievement>().orderByAsc(Achievement::getSortOrder)
        );
        return Result.ok(Map.of("list", result.getRecords(), "total", result.getTotal()));
    }

    @PostMapping("/achievement/add")
    public Result<?> addAchievement(@RequestBody Achievement achievement) {
        achievement.setCreateTime(LocalDateTime.now());
        achievementMapper.insert(achievement);
        return Result.ok(Map.of("id", achievement.getId()));
    }

    @PostMapping("/achievement/update")
    public Result<?> updateAchievement(@RequestBody Achievement achievement) {
        achievementMapper.updateById(achievement);
        return Result.ok();
    }

    @PostMapping("/achievement/delete")
    public Result<?> deleteAchievement(@RequestBody Map<String, Object> params) {
        if (params.get("id") == null) return Result.fail("id 不能为空");
        Long id = Long.valueOf(params.get("id").toString());
        achievementMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/user/list")
    public Result<?> listUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<User> result = userMapper.selectPage(
            new Page<>(page, size),
            new LambdaQueryWrapper<User>().orderByDesc(User::getId)
        );
        List<Map<String, Object>> anonymized = result.getRecords().stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("userCode", u.getUserCode());
            m.put("nickname", u.getNickname());
            m.put("coin", u.getCoin());
            m.put("totalLearnDays", u.getTotalLearnDays());
            m.put("streakDays", u.getStreakDays());
            m.put("phone", u.getPhone() != null ? anonymizePhone(u.getPhone()) : "");
            m.put("createTime", u.getCreateTime());
            return m;
        }).collect(java.util.stream.Collectors.toList());
        return Result.ok(Map.of("list", anonymized, "total", result.getTotal()));
    }

    @GetMapping("/dashboard")
    public Result<?> getDashboard() {
        long userCount = userMapper.selectCount(null);
        long sentenceCount = sentenceMapper.selectCount(null);
        long quizCount = quizMapper.selectCount(null);
        long cultureCount = cultureMapper.selectCount(null);
        return Result.ok(Map.of(
            "userCount", userCount,
            "sentenceCount", sentenceCount,
            "quizCount", quizCount,
            "cultureCount", cultureCount
        ));
    }

    @GetMapping("/export/{type}")
    public ResponseEntity<org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody> exportData(@PathVariable String type) {
        try {
            String csv = generateCsv(type);
            String filename = type + "_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".csv";
            Path tempFile = Files.createTempFile("export_", ".csv");
            Files.writeString(tempFile, "\uFEFF" + csv, StandardCharsets.UTF_8);

            org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody stream = outputStream -> {
                try {
                    Files.copy(tempFile, outputStream);
                } finally {
                    Files.deleteIfExists(tempFile);
                }
            };

            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(stream);
        } catch (Exception e) {
            log.error("导出失败: {}", e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/import/{type}")
    public Result<?> importData(@PathVariable String type, @RequestParam("file") MultipartFile file) {
        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            if (content.startsWith("\uFEFF")) content = content.substring(1);

            String[] lines = content.split("\n");
            if (lines.length < 2) return Result.error("文件内容为空");

            String[] headers = lines[0].split(",");
            int imported = 0;

            for (int i = 1; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                String[] values = line.split(",", -1);

                switch (type) {
                    case "sentence":
                        if (values.length >= 2) {
                            DialectSentence s = new DialectSentence();
                            s.setDialect(values[0].trim());
                            s.setSentenceTitle(values.length > 1 ? values[1].trim() : "");
                            s.setCreateTime(LocalDateTime.now());
                            sentenceMapper.insert(s);
                            imported++;
                        }
                        break;
                    case "quiz":
                        if (values.length >= 7) {
                            Quiz q = new Quiz();
                            q.setLevelType(values[0].trim());
                            q.setQuestionText(values[1].trim());
                            q.setOptionA(values[2].trim());
                            q.setOptionB(values[3].trim());
                            q.setOptionC(values[4].trim());
                            q.setOptionD(values[5].trim());
                            q.setCorrectOption(values[6].trim());
                            if (values.length > 7) q.setDifficulty(Integer.parseInt(values[7].trim()));
                            quizMapper.insert(q);
                            imported++;
                        }
                        break;
                    case "culture":
                        if (values.length >= 4) {
                            DialectCulture c = new DialectCulture();
                            c.setDialect(values[0].trim());
                            c.setCategory(values[1].trim());
                            c.setTitle(values[2].trim());
                            c.setVideoUrl(values[3].trim());
                            if (values.length > 4) c.setCoverUrl(values[4].trim());
                            if (values.length > 5) c.setIsFree(Integer.parseInt(values[5].trim()));
                            cultureMapper.insert(c);
                            imported++;
                        }
                        break;
                }
            }
            return Result.ok(Map.of("imported", imported));
        } catch (Exception e) {
            log.error("导入失败: {}", e.getMessage());
            return Result.error("导入失败: " + e.getMessage());
        }
    }

    private String generateCsv(String type) {
        StringBuilder sb = new StringBuilder();
        switch (type) {
            case "sentence":
                sb.append("方言,例句标题,视频URL\n");
                sentenceMapper.selectList(null).forEach(s ->
                    sb.append(csvEscape(s.getDialect())).append(",")
                      .append(csvEscape(s.getSentenceTitle())).append(",")
                      .append("").append("\n")
                );
                break;
            case "quiz":
                sb.append("题型,题目,选项A,选项B,选项C,选项D,正确答案,难度\n");
                quizMapper.selectList(null).forEach(q ->
                    sb.append(csvEscape(q.getLevelType())).append(",")
                      .append(csvEscape(q.getQuestionText())).append(",")
                      .append(csvEscape(q.getOptionA())).append(",")
                      .append(csvEscape(q.getOptionB())).append(",")
                      .append(csvEscape(q.getOptionC())).append(",")
                      .append(csvEscape(q.getOptionD())).append(",")
                      .append(csvEscape(q.getCorrectOption())).append(",")
                      .append(q.getDifficulty() != null ? q.getDifficulty() : "").append("\n")
                );
                break;
            case "culture":
                sb.append("方言,分类,标题,视频URL,封面URL,是否免费\n");
                cultureMapper.selectList(null).forEach(c ->
                    sb.append(csvEscape(c.getDialect())).append(",")
                      .append(csvEscape(c.getCategory())).append(",")
                      .append(csvEscape(c.getTitle())).append(",")
                      .append(csvEscape(c.getVideoUrl())).append(",")
                      .append(csvEscape(c.getCoverUrl())).append(",")
                      .append(c.getIsFree() != null ? c.getIsFree() : "").append("\n")
                );
                break;
            case "user":
                sb.append("ID,用户编码,昵称,方言币,学习天数,连续天数,总例句数\n");
                userMapper.selectList(null).forEach(u ->
                    sb.append(u.getId()).append(",")
                      .append(csvEscape(u.getUserCode())).append(",")
                      .append(csvEscape(anonymizeNickname(u.getNickname()))).append(",")
                      .append(u.getCoin() != null ? u.getCoin() : 0).append(",")
                      .append(u.getTotalLearnDays() != null ? u.getTotalLearnDays() : 0).append(",")
                      .append(u.getStreakDays() != null ? u.getStreakDays() : 0).append(",")
                      .append(u.getTotalSentences() != null ? u.getTotalSentences() : 0).append("\n")
                );
                break;
            default:
                sb.append("无数据\n");
        }
        return sb.toString();
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private String anonymizeNickname(String nickname) {
        if (nickname == null || nickname.length() <= 1) return "***";
        if (nickname.length() == 2) return nickname.charAt(0) + "*";
        return nickname.charAt(0) + "***" + nickname.charAt(nickname.length() - 1);
    }

    private String anonymizePhone(String phone) {
        if (phone == null || phone.length() < 7) return "***";
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    @GetMapping("/variants")
    public Result<?> listVariants() {
        List<Map<String, Object>> variants = jdbcTemplate.query(
            "SELECT dialect, variant, variant_name, COUNT(DISTINCT sentence_id) as sentence_count FROM t_audio_template WHERE is_active = 1 AND variant_name IS NOT NULL GROUP BY dialect, variant, variant_name ORDER BY dialect, variant",
            (rs, rowNum) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("dialect", rs.getString("dialect"));
                m.put("variant", rs.getString("variant"));
                m.put("variantName", rs.getString("variant_name"));
                m.put("sentenceCount", rs.getLong("sentence_count"));
                return m;
            }
        );

        Map<String, Long> standardAudioCounts = new LinkedHashMap<>();
        Map<String, Long> testAudioCounts = new LinkedHashMap<>();
        Map<String, Long> materialCounts = new LinkedHashMap<>();
        try {
            standardAudioCounts = cosAudioService.countByPrefix(cosAudioService.getStandardBucket(), 2);
        } catch (Exception e) {
            log.warn("获取标准音频COS统计失败: {}", e.getMessage());
        }
        try {
            testAudioCounts = cosAudioService.countByPrefix(cosAudioService.getTestBucket(), 2);
        } catch (Exception e) {
            log.warn("获取测试音频COS统计失败: {}", e.getMessage());
        }
        try {
            materialCounts = cosAudioService.countByPrefix(cosAudioService.getMaterialBucket(), 2);
        } catch (Exception e) {
            log.warn("获取素材COS统计失败: {}", e.getMessage());
        }

        List<Map<String, Object>> unlockStats = jdbcTemplate.query(
            "SELECT variant, variant_name, COUNT(DISTINCT user_id) as user_count, COUNT(*) as unlock_count FROM t_user_unlocked_variant GROUP BY variant, variant_name",
            (rs, rowNum) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("variant", rs.getString("variant"));
                m.put("variantName", rs.getString("variant_name"));
                m.put("userCount", rs.getLong("user_count"));
                m.put("unlockCount", rs.getLong("unlock_count"));
                return m;
            }
        );
        Map<String, Map<String, Object>> unlockMap = new LinkedHashMap<>();
        for (Map<String, Object> u : unlockStats) {
            unlockMap.put((String) u.get("variant"), u);
        }
        for (Map<String, Object> v : variants) {
            String key = v.get("dialect") + ":" + v.get("variant");
            v.put("standardAudioCount", standardAudioCounts.getOrDefault(key, 0L));
            v.put("testAudioCount", testAudioCounts.getOrDefault(key, 0L));
            v.put("materialCount", materialCounts.getOrDefault(key, 0L));
            v.put("audioCount", standardAudioCounts.getOrDefault(key, 0L) + testAudioCounts.getOrDefault(key, 0L));
            String variantKey = (String) v.get("variant");
            if (unlockMap.containsKey(variantKey)) {
                Map<String, Object> u = unlockMap.get(variantKey);
                v.put("userCount", u.get("userCount"));
                v.put("unlockCount", u.get("unlockCount"));
            } else {
                v.put("userCount", 0L);
                v.put("unlockCount", 0L);
            }
        }
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> v : variants) {
            String dialect = (String) v.get("dialect");
            grouped.computeIfAbsent(dialect, k -> new ArrayList<>()).add(v);
        }

        Map<String, Object> bucketInfo = new LinkedHashMap<>();
        bucketInfo.put("standardBucket", cosAudioService.getStandardBucket());
        bucketInfo.put("testBucket", cosAudioService.getTestBucket());
        bucketInfo.put("materialBucket", cosAudioService.getMaterialBucket());
        bucketInfo.put("standardAudioTotal", standardAudioCounts.values().stream().mapToLong(Long::longValue).sum());
        bucketInfo.put("testAudioTotal", testAudioCounts.values().stream().mapToLong(Long::longValue).sum());
        bucketInfo.put("materialTotal", materialCounts.values().stream().mapToLong(Long::longValue).sum());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("variants", grouped);
        result.put("bucketInfo", bucketInfo);
        return Result.ok(result);
    }

    @GetMapping("/db/tables")
    public Result<?> listDbTables() {
        jdbcTemplate.execute("SET NAMES utf8mb4");
        List<Map<String, Object>> tables = jdbcTemplate.query(
            "SELECT TABLE_NAME, TABLE_COMMENT, TABLE_ROWS, CREATE_TIME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME",
            (rs, rowNum) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("tableName", rs.getString("TABLE_NAME"));
                m.put("comment", rs.getString("TABLE_COMMENT"));
                m.put("rows", rs.getLong("TABLE_ROWS"));
                m.put("createTime", rs.getTimestamp("CREATE_TIME") != null ? rs.getTimestamp("CREATE_TIME").toLocalDateTime().toString() : "");
                return m;
            }
        );
        return Result.ok(tables);
    }

    @GetMapping("/db/table/{name}")
    public Result<?> getTableStructure(@PathVariable String name) {
        jdbcTemplate.execute("SET NAMES utf8mb4");
        List<Map<String, Object>> columns = jdbcTemplate.query(
            "SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_KEY, COLUMN_DEFAULT, COLUMN_COMMENT, EXTRA FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? ORDER BY ORDINAL_POSITION",
            new Object[]{name},
            (rs, rowNum) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("columnName", rs.getString("COLUMN_NAME"));
                m.put("columnType", rs.getString("COLUMN_TYPE"));
                m.put("nullable", rs.getString("IS_NULLABLE"));
                m.put("key", rs.getString("COLUMN_KEY"));
                m.put("defaultValue", rs.getString("COLUMN_DEFAULT"));
                m.put("comment", rs.getString("COLUMN_COMMENT"));
                m.put("extra", rs.getString("EXTRA"));
                return m;
            }
        );
        List<Map<String, Object>> indexes = jdbcTemplate.query(
            "SELECT INDEX_NAME, COLUMN_NAME, NON_UNIQUE, SEQ_IN_INDEX FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? ORDER BY INDEX_NAME, SEQ_IN_INDEX",
            new Object[]{name},
            (rs, rowNum) -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("indexName", rs.getString("INDEX_NAME"));
                m.put("columnName", rs.getString("COLUMN_NAME"));
                m.put("nonUnique", rs.getInt("NON_UNIQUE"));
                return m;
            }
        );
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("columns", columns);
        result.put("indexes", indexes);
        return Result.ok(result);
    }
}
