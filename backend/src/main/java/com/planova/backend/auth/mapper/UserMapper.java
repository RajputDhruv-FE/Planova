package com.planova.backend.auth.mapper;

import com.planova.backend.auth.dto.response.UserProfileResponse;
import com.planova.backend.auth.entity.User;
import org.modelmapper.ModelMapper;
import org.modelmapper.TypeMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    private final TypeMap<User, UserProfileResponse> profile;

    @Autowired
    public UserMapper(ModelMapper mapper) {
        profile = mapper.createTypeMap(User.class, UserProfileResponse.class);
        profile.addMappings(fields -> {
            fields.skip(UserProfileResponse::setId);
            fields.skip(UserProfileResponse::setAuthProviders);
            fields.map(User::getName, UserProfileResponse::setName);
            fields.map(User::getEmail, UserProfileResponse::setEmail);
            fields.map(User::getVersion, UserProfileResponse::setVersion);
        });
        mapper.validate();
    }

    public UserProfileResponse toProfile(User user) {
        UserProfileResponse response = profile.map(user);
        response.setId(user.getId().toString());
        return response;
    }
}
