package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import java.util.Set;
import java.util.TreeSet;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.Role;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;

/** Public view of a user. It never carries the password hash. */
public record UserDto(Long id, String username, String email, Set<String> roles) {

    public static UserDto from(UserEntity user) {
        Set<String> roles = new TreeSet<>();
        for (Role role : user.getRoles()) {
            roles.add(role.name());
        }
        return new UserDto(user.getId(), user.getUsername(), user.getEmail(), roles);
    }
}
