package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDTO {

    private String message;
    private UserResponseDTO user;
    private String accessToken;
    private String tokenType;
    private String refreshToken;
    private Long expiresIn;

    public AuthResponseDTO(String message, UserResponseDTO user, String accessToken, String tokenType) {
        this(message, user, accessToken, tokenType, null, null);
    }
}
