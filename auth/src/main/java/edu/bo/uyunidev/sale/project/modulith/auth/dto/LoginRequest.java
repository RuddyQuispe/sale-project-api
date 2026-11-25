package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Size(max = 128) String password) {

    @Override
    public String toString() {
        // Keeps the password out of logs
        return "LoginRequest[username=" + username + "]";
    }
}
