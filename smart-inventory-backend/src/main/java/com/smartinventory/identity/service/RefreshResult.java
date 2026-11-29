package com.smartinventory.identity.service;

public record RefreshResult(int status, String accessToken, String refreshToken) {
}
