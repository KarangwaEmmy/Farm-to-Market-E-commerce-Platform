package com.farmtomarket.user.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.farmtomarket.audit.service.AuditService;
import com.farmtomarket.auth.repository.RefreshTokenRepository;
import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.common.enums.UserStatus;
import com.farmtomarket.common.exception.BusinessRuleException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.user.dto.UpdateProfileRequest;
import com.farmtomarket.user.dto.UserResponse;
import com.farmtomarket.user.dto.UserStatusRequest;
import com.farmtomarket.user.entity.User;
import com.farmtomarket.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final BuyerProfileRepository buyerProfileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String query, UserStatus status, String roleCode,
                                             int page, int size) {
        String q = StringUtils.hasText(query) ? "%" + query.trim().toLowerCase() + "%" : null;
        String role = StringUtils.hasText(roleCode) ? roleCode.trim().toUpperCase() : null;
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<User> users = userRepository.search(q, status, role, pageable);

        List<Long> ids = users.getContent().stream().map(User::getId).toList();
        Map<Long, FarmerProfile> farmers = ids.isEmpty() ? Map.of()
                : farmerProfileRepository.findByUserIdIn(ids).stream()
                        .collect(Collectors.toMap(f -> f.getUser().getId(), Function.identity()));
        Map<Long, BuyerProfile> buyers = ids.isEmpty() ? Map.of()
                : buyerProfileRepository.findByUserIdIn(ids).stream()
                        .collect(Collectors.toMap(b -> b.getUser().getId(), Function.identity()));

        return PageResponse.from(users, user -> UserResponse.from(
                user, farmers.get(user.getId()), buyers.get(user.getId())));
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long actorId, boolean admin, UUID publicId) {
        User user = loadDetailed(publicId);
        if (!admin && !user.getId().equals(actorId)) {
            throw new ForbiddenOperationException("You can only view your own account.");
        }
        return build(user);
    }

    @Transactional
    public UserResponse update(Long actorId, boolean admin, UUID publicId, UpdateProfileRequest request) {
        User user = loadDetailed(publicId);
        if (!admin && !user.getId().equals(actorId)) {
            throw new ForbiddenOperationException("You can only update your own account.");
        }
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(request.phone());
        auditService.log(actorId, "USER_PROFILE_UPDATED", "USER", user.getPublicId().toString(),
                "Profile updated");
        return build(user);
    }

    @Transactional
    public UserResponse updateStatus(Long actorId, UUID publicId, UserStatusRequest request) {
        User user = loadDetailed(publicId);
        if (user.getId().equals(actorId)) {
            throw new BusinessRuleException("Administrators cannot change the status of their own account.");
        }
        user.setStatus(request.status());
        if (request.status() == UserStatus.SUSPENDED) {
            refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
        }
        auditService.log(actorId, "USER_STATUS_CHANGED", "USER", user.getPublicId().toString(),
                "New status: " + request.status() + (request.reason() == null ? "" : " (" + request.reason() + ")"));
        return build(user);
    }

    @Transactional(readOnly = true)
    public List<String> roles(Long actorId, boolean admin, UUID publicId) {
        User user = loadDetailed(publicId);
        if (!admin && !user.getId().equals(actorId)) {
            throw new ForbiddenOperationException("You can only view your own roles.");
        }
        return user.getRoles().stream().map(r -> r.getCode()).sorted().toList();
    }

    private User loadDetailed(UUID publicId) {
        return userRepository.findDetailedByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private UserResponse build(User user) {
        FarmerProfile farmer = farmerProfileRepository.findByUserId(user.getId()).orElse(null);
        BuyerProfile buyer = buyerProfileRepository.findByUserId(user.getId()).orElse(null);
        return UserResponse.from(user, farmer, buyer);
    }
}
