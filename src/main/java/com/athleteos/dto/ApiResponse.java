package com.athleteos.dto;

public record ApiResponse(
    boolean success,
    String message
) {}
