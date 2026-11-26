package com.farmtomarket.buyer.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.buyer.dto.BuyerProfileRequest;
import com.farmtomarket.buyer.dto.BuyerProfileResponse;
import com.farmtomarket.buyer.entity.BuyerProfile;
import com.farmtomarket.buyer.repository.BuyerProfileRepository;
import com.farmtomarket.common.exception.ResourceNotFoundException;

@Service
@RequiredArgsConstructor
public class BuyerService {

    private final BuyerProfileRepository buyerProfileRepository;

    @Transactional(readOnly = true)
    public BuyerProfileResponse getProfile(Long userId) {
        return toResponse(load(userId));
    }

    @Transactional
    public BuyerProfileResponse updateProfile(Long userId, BuyerProfileRequest request) {
        BuyerProfile buyer = load(userId);
        buyer.setBusinessName(request.businessName());
        buyer.setBuyerType(request.buyerType());
        buyer.setTinNumber(request.tinNumber());
        return toResponse(buyer);
    }

    private BuyerProfile load(Long userId) {
        return buyerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Buyer profile not found."));
    }

    private BuyerProfileResponse toResponse(BuyerProfile buyer) {
        return new BuyerProfileResponse(
                buyer.getPublicId().toString(),
                buyer.getBusinessName(),
                buyer.getBuyerType().name(),
                buyer.getTinNumber(),
                buyer.getUser().getEmail(),
                buyer.getUser().fullName());
    }
}
