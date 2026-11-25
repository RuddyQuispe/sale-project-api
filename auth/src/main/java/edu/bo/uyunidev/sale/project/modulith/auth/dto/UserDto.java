package edu.bo.uyunidev.sale.project.modulith.auth.dto;

/** Public view of a user. It never carries the password hash. */
public record UserDto(Long id, String username, String email) {
}
