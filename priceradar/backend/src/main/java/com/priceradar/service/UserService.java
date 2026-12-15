package com.priceradar.service;

import com.priceradar.dto.AuthDtos.UpdateSettingsRequest;
import com.priceradar.dto.AuthDtos.UserResponse;
import com.priceradar.entity.User;
import com.priceradar.exception.NotFoundException;
import com.priceradar.mapper.UserMapper;
import com.priceradar.repository.UserRepository;
import com.priceradar.util.Sanitizer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return UserMapper.toResponse(load(userId));
    }

    @Transactional
    public UserResponse updateSettings(Long userId, UpdateSettingsRequest request) {
        User user = load(userId);
        user.setName(Sanitizer.plainText(request.name(), 120));
        String notificationEmail = request.notificationEmail();
        user.setNotificationEmail(notificationEmail == null || notificationEmail.isBlank()
                ? null : AuthService.normalizeEmail(notificationEmail));
        user.setNotifyPriceDrop(request.notifyPriceDrop());
        user.setNotifyTargetReached(request.notifyTargetReached());
        user.setMinDropPercent(request.minDropPercent());
        return UserMapper.toResponse(user);
    }

    private User load(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Usuário não encontrado"));
    }
}
