package com.minimall.user;

public record AuthResponse(String token, UserView user) {
}
