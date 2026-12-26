// dto/LoginRequest.java
package com.campuspulse.backend.dto;

import jakarta.validation.constraints.*;

public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password) {
}