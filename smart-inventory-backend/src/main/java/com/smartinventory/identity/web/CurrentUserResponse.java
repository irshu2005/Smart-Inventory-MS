package com.smartinventory.identity.web;

public record CurrentUserResponse(long id, String username, String role, boolean active, boolean mustChangePassword) {
}
