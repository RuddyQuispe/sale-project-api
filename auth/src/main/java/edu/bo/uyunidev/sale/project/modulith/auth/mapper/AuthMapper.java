package edu.bo.uyunidev.sale.project.modulith.auth.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import edu.bo.uyunidev.sale.project.modulith.auth.dto.AuthTokens;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.TokenResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.UserDto;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface AuthMapper {

    UserDto toUserDto(UserEntity user);

    @Mapping(target = "accessToken", source = "accessToken.value")
    @Mapping(target = "tokenType", constant = "Bearer")
    @Mapping(target = "expiresIn", expression = "java(tokens.accessToken().expiresIn().toSeconds())")
    TokenResponse toTokenResponse(AuthTokens tokens);
}
