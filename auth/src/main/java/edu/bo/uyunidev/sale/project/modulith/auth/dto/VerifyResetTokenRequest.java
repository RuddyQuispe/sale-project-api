package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyResetTokenRequest(@NotBlank @Size(max = 64) String token) {
}
