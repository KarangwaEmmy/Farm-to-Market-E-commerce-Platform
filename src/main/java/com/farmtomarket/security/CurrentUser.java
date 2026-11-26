package com.farmtomarket.security;

import java.util.Optional;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.exception.UnauthorizedException;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.user.entity.User;
import com.farmtomarket.user.repository.UserRepository;

/**
 * Resolves the authenticated caller and enforces profile ownership at the
 * service boundary. Controllers should pass this object (or plain ids) to
 * services so business rules remain testable without a web context.
 */
@Component
@RequiredArgsConstructor
public class CurrentUser {

    private final UserRepository userRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final BuyerProfileRepository buyerProfileRepository;

    public UserPrincipal principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal userPrincipal)) {
            throw new UnauthorizedException("Authentication is required for this operation.");
        }
        return userPrincipal;
    }

    public Optional<UserPrincipal> optionalPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal userPrincipal)) {
            return Optional.empty();
        }
        return Optional.of(userPrincipal);
    }

    public Long id() {
        return principal().getId();
    }

    public User entity() {
        return userRepository.findDetailedById(id())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user no longer exists."));
    }

    public boolean isAdmin() {
        return principal().getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    public FarmerProfile requireFarmerProfile() {
        return farmerProfileRepository.findByUserId(id())
                .orElseThrow(() -> new ForbiddenOperationException(
                        "A farmer profile is required for this operation."));
    }

    public BuyerProfile requireBuyerProfile() {
        return buyerProfileRepository.findByUserId(id())
                .orElseThrow(() -> new ForbiddenOperationException(
                        "A buyer profile is required for this operation."));
    }

    public Long requireFarmerId() {
        return requireFarmerProfile().getId();
    }

    public Long requireBuyerId() {
        return requireBuyerProfile().getId();
    }
}
