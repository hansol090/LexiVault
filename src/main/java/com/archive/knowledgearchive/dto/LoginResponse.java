
package com.archive.knowledgearchive.dto;

public record LoginResponse(
    Long userId,
    String name,
    String email,
    String token
) {}
