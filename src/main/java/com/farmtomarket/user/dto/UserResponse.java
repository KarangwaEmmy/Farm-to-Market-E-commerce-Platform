package com.farmtomarket.user.dto;

import java.util.List;

import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.user.entity.User;

public record UserResponse(
        String id,
        String email,
        String firstName,
        String lastName,
        String phone,
        String status,
        boolean emailVerified,
        List<String> roles,
        String farmerProfileId,
        String farmerVerificationStatus,
        String buyerProfileId,
        String buyerBusinessName
) {

    public static UserResponse from(User user, FarmerProfile farmer, BuyerProfile buyer) {
        return new UserResponse(
                user.getPublicId().toString(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getPhone(),
                user.getStatus().name(),
                user.isEmailVerified(),
                user.getRoles().stream().map(r -> r.getCode()).sorted().toList(),
                farmer == null ? null : farmer.getPublicId().toString(),
                farmer == null ? null : farmer.getVerificationStatus().name(),
                buyer == null ? null : buyer.getPublicId().toString(),
                buyer == null ? null : buyer.getBusinessName());
    }
}
