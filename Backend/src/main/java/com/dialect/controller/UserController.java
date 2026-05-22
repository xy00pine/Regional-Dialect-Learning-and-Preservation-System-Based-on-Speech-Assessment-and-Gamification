package com.dialect.controller;

import com.dialect.common.FileValidator;
import com.dialect.common.Result;
import com.dialect.dto.UserInitDTO;
import com.dialect.entity.User;
import com.dialect.service.UserService;
import com.dialect.service.WechatService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final WechatService wechatService;
    
    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> params) {
        String code = params.get("code");
        if (code == null || code.isEmpty()) {
            return Result.fail("code is required");
        }
        
        User user = wechatService.loginByCode(code);
        if (user == null) {
            return Result.fail("login failed");
        }
        
        return Result.ok(Map.of(
                "userId", user.getId(),
                "nickname", user.getNickname() != null ? user.getNickname() : "",
                "avatarUrl", user.getAvatarUrl() != null ? user.getAvatarUrl() : "",
                "coin", user.getCoin() != null ? user.getCoin() : 0
        ));
    }

    @PostMapping("/init")
    public Result<Map<String, Object>> init(@RequestBody @Valid UserInitDTO dto) {
        User u = userService.getOrCreateByOpenId(dto.getOpenId());
        return Result.ok(Map.of(
                "userId", u.getId(),
                "nickname", u.getNickname() != null ? u.getNickname() : "",
                "coin", u.getCoin()
        ));
    }

    @GetMapping("/profile")
    public Result<Map<String, Object>> profile(@RequestParam(required = false) Long userId) {
        return Result.ok(userService.getProfile(userId));
    }
    
    @PostMapping("/profile")
    public Result<Map<String, Object>> updateProfile(@RequestBody Map<String, Object> params) {
        Long userId = params.get("userId") != null ? Long.valueOf(params.get("userId").toString()) : null;
        if (userId == null) {
            return Result.fail("userId is required");
        }
        
        User user = userService.getById(userId);
        if (user == null) {
            return Result.fail("user not found");
        }
        
        if (params.containsKey("nickname") && params.get("nickname") != null) {
            user.setNickname(params.get("nickname").toString());
        }
        user.setUpdateTime(LocalDateTime.now());
        userService.updateById(user);
        
        return Result.ok(Map.of(
                "userId", user.getId(),
                "nickname", user.getNickname() != null ? user.getNickname() : ""
        ));
    }
    
    @PostMapping("/avatar")
    public Result<Map<String, Object>> uploadAvatar(
            @RequestParam Long userId,
            @RequestParam("avatar") MultipartFile file) {
        
        User user = userService.getById(userId);
        if (user == null) {
            return Result.fail("user not found");
        }
        
        if (file == null || file.isEmpty()) {
            return Result.fail("avatar file is required");
        }
        
        String validateErr = FileValidator.validateImage(file);
        if (validateErr != null) {
            return Result.fail(validateErr);
        }
        
        try {
            Path avatarDir = Paths.get(uploadBaseDir, "avatars");
            Files.createDirectories(avatarDir);
            
            String ext = "png";
            String fn = file.getOriginalFilename();
            if (fn != null && fn.contains(".")) {
                ext = fn.substring(fn.lastIndexOf('.') + 1);
            }
            
            String fileName = "avatar_" + userId + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
            Path targetPath = avatarDir.resolve(fileName);
            Files.copy(file.getInputStream(), targetPath);
            
            String avatarUrl = "/upload/avatars/" + fileName;
            user.setAvatarUrl(avatarUrl);
            user.setUpdateTime(LocalDateTime.now());
            userService.updateById(user);
            
            return Result.ok(Map.of(
                    "userId", user.getId(),
                    "avatarUrl", avatarUrl
            ));
        } catch (IOException e) {
            return Result.fail("upload failed: " + e.getMessage());
        }
    }

    @GetMapping("/badges")
    public Result<List<Map<String, Object>>> badges(@RequestParam(required = false) Long userId) {
        return Result.ok(userService.getBadges(userId));
    }

    @GetMapping("/check-nickname")
    public Result<Map<String, Object>> checkNickname(@RequestParam String nickname) {
        if (nickname == null || nickname.trim().isEmpty()) {
            return Result.ok(Map.of("exists", false));
        }
        boolean exists = userService.checkNicknameExists(nickname.trim());
        return Result.ok(Map.of("exists", exists));
    }

    @GetMapping("/unread-count")
    public Result<Integer> unreadCount(@RequestParam(required = false) Long userId) {
        return Result.ok(userService.getUnreadCount(userId));
    }

    @PostMapping("/bind-phone")
    public Result<Map<String, Object>> bindPhone(@RequestBody Map<String, Object> params) {
        Long userId = params.get("userId") != null ? Long.valueOf(params.get("userId").toString()) : null;
        String phoneCode = params.get("code") != null ? params.get("code").toString() : null;
        if (userId == null) {
            return Result.fail("userId is required");
        }
        if (phoneCode == null || phoneCode.isEmpty()) {
            return Result.fail("code is required");
        }
        String phone = wechatService.getPhoneNumber(phoneCode);
        if (phone == null || phone.isEmpty()) {
            return Result.fail("获取手机号失败");
        }
        User user = userService.getById(userId);
        if (user == null) {
            return Result.fail("user not found");
        }
        user.setPhone(phone);
        user.setUpdateTime(LocalDateTime.now());
        userService.updateById(user);
        return Result.ok(Map.of("phone", phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4)));
    }

    @GetMapping("/phone-status")
    public Result<Map<String, Object>> phoneStatus(@RequestParam Long userId) {
        try {
            User user = userService.getById(userId);
            Map<String, Object> res = new LinkedHashMap<>();
            if (user == null || user.getPhone() == null || user.getPhone().isEmpty()) {
                res.put("bound", false);
                res.put("phone", "");
            } else {
                res.put("bound", true);
                String p = user.getPhone();
                res.put("phone", p.length() >= 7 ? p.substring(0, 3) + "****" + p.substring(p.length() - 4) : "***");
            }
            return Result.ok(res);
        } catch (Exception e) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("bound", false);
            res.put("phone", "");
            return Result.ok(res);
        }
    }
}