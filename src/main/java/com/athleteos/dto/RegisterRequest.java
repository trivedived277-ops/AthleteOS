package com.athleteos.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(

    @NotBlank
    @Size(min = 2, max = 120)
    String fullName,

    @NotBlank
    @Email
    @Size(max = 254)
    String email,

    @NotBlank
    @Size(min = 12, max = 64)
    String password,

    @NotNull
    @Positive
    Long sportId

) {}
