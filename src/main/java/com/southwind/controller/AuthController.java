package com.southwind.controller;

import com.southwind.common.Result;
import com.southwind.dto.LoginRequest;
import com.southwind.service.AuthService;
import com.southwind.vo.LoginVO;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody LoginRequest request, HttpSession session) {
        LoginVO vo = authService.login(request);
        session.setAttribute("userId", vo.getUserId());
        session.setAttribute("username", vo.getUsername());
        return Result.ok(vo);
    }

    /**
     * 退出登录。invalidate 让整个会话作废，不是只清掉那两个属性——
     * 只清属性的话 Session 对象还活着，会话 ID 还能用。
     */
    @PostMapping("/logout")
    public Result<Void> logout(HttpSession session) {
        session.invalidate();
        return Result.ok(null);
    }
}
