package com.priceradar.mapper;

import com.priceradar.dto.AuthDtos.UserResponse;
import com.priceradar.entity.User;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(User u) {
        return new UserResponse(
                u.getId(), u.getName(), u.getEmail(), u.getRole().name(),
                u.getNotificationEmail(), u.isNotifyPriceDrop(), u.isNotifyTargetReached(),
                u.getMinDropPercent(), u.getCreatedAt());
    }
}
