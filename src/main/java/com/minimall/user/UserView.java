package com.minimall.user;

import java.time.LocalDateTime;

public record UserView(long id, String username, String nickname, String role, LocalDateTime createdAt) {

    public static UserView of(User user) {
        return new UserView(user.id(), user.username(), user.nickname(), user.role(), user.createdAt());
    }
}
