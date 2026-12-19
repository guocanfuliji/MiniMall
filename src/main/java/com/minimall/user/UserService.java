package com.minimall.user;

import com.minimall.common.BizException;
import com.minimall.common.ErrorCode;
import com.minimall.common.JwtService;
import com.minimall.common.PasswordHasher;
import com.minimall.common.Roles;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final JwtService jwtService;

    public UserService(UserRepository userRepository, JwtService jwtService) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().trim();
        if (userRepository.findByUsername(username).isPresent()) {
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }
        String nickname = (request.nickname() == null || request.nickname().isBlank())
                ? username : request.nickname().trim();
        long id;
        try {
            id = userRepository.insert(username, PasswordHasher.hash(request.password()), nickname,
                    Roles.USER, LocalDateTime.now());
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }
        User user = userRepository.findById(id).orElseThrow();
        return new AuthResponse(jwtService.issue(user.id(), user.role()), UserView.of(user));
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> new BizException(ErrorCode.LOGIN_FAILED));
        if (!PasswordHasher.matches(request.password(), user.passwordHash())) {
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        return new AuthResponse(jwtService.issue(user.id(), user.role()), UserView.of(user));
    }

    public UserView getView(long userId) {
        return userRepository.findById(userId)
                .map(UserView::of)
                .orElseThrow(() -> new BizException(ErrorCode.UNAUTHORIZED));
    }
}
