package com.minimall.user;

import com.minimall.common.ApiResult;
import com.minimall.common.LoginUser;
import com.minimall.common.RequireLogin;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ApiResult<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResult.ok(userService.register(request));
    }

    @PostMapping("/login")
    public ApiResult<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResult.ok(userService.login(request));
    }

    @GetMapping("/me")
    @RequireLogin
    public ApiResult<UserView> me(LoginUser loginUser) {
        return ApiResult.ok(userService.getView(loginUser.id()));
    }
}
