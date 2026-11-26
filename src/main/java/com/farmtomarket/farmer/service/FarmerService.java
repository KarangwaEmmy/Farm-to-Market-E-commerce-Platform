package com.farmtomarket.farmer.service;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.farmtomarket.audit.service.AuditService;
import com.farmtomarket.common.enums.FarmerVerificationStatus;
import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.farmer.dto.FarmerResponse;
import com.farmtomarket.farmer.dto.FarmerSummary;
import com.farmtomarket.farmer.dto.UpdateFarmerRequest;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.user.entity.User;
import com.farmtomarket.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class FarmerService {

    private final FarmerProfileRepository farmerProfileRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public FarmerResponse me(Long userId) {
        return toResponse(requireProfile(userId));
    }

    @Transactional
    public FarmerResponse updateMe(Long userId, UpdateFarmerRequest request) {
        FarmerProfile profile = requireProfile(userId);
        profile.setBusinessName(request.businessName().trim());
        profile.setNationalId(StringUtils.hasText(request.nationalId()) ? request.nationalId().trim() : null);
        profile.setBio(request.bio());
        profile.setDistrict(request.district());
        farmerProfileRepository.save(profile);
        auditService.log(userId, "FARMER_PROFILE_UPDATE", "FarmerProfile",
                profile.getPublicId().toString(), "Farmer updated business profile.");
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public PageResponse<FarmerResponse> list(FarmerVerificationStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size),
                Sort.by(Sort.Direction.ASC, "createdAt"));
        Page<FarmerProfile> farmers = status == null
                ? farmerProfileRepository.findAllBy(pageable)
                : farmerProfileRepository.findByVerificationStatus(status, pageable);
        return PageResponse.from(farmers, this::toResponse);
    }

    @Transactional(readOnly = true)
    public FarmerSummary getPublicProfile(java.util.UUID publicId) {
        FarmerProfile profile = farmerProfileRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer not found."));
        return new FarmerSummary(profile.getPublicId(), profile.getBusinessName(), profile.getDistrict(),
                profile.getBio(), profile.getVerificationStatus().name());
    }

    @Transactional
    public FarmerResponse review(Long adminId, java.util.UUID publicId, boolean approved, String reason) {
        FarmerProfile profile = farmerProfileRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer not found."));
        if (profile.getVerificationStatus() == FarmerVerificationStatus.APPROVED && approved) {
            throw new BadRequestException("This farmer is already approved.");
        }
        User admin = userRepository.getReferenceById(adminId);
        if (approved) {
            profile.setVerificationStatus(FarmerVerificationStatus.APPROVED);
            profile.setRejectionReason(null);
            profile.setApprovedAt(java.time.Instant.now());
        } else {
            if (!StringUtils.hasText(reason)) {
                throw new BadRequestException("A rejection reason is required.");
            }
            profile.setVerificationStatus(FarmerVerificationStatus.REJECTED);
            profile.setRejectionReason(reason);
            profile.setApprovedAt(null);
        }
        profile.setApprovedBy(admin);
        farmerProfileRepository.save(profile);
        auditService.log(adminId, approved ? "FARMER_APPROVE" : "FARMER_REJECT", "FarmerProfile",
                profile.getPublicId().toString(), "Verification=" + profile.getVerificationStatus());
        return toResponse(profile);
    }

    private FarmerProfile requireProfile(Long userId) {
        return farmerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A farmer profile is required."));
    }

    private FarmerResponse toResponse(FarmerProfile profile) {
        User user = profile.getUser();
        return new FarmerResponse(
                profile.getPublicId(),
                user.getPublicId(),
                profile.getBusinessName(),
                profile.getNationalId(),
                profile.getBio(),
                profile.getDistrict(),
                profile.getVerificationStatus().name(),
                profile.getRejectionReason(),
                profile.getApprovedAt(),
                user.getEmail(),
                user.fullName(),
                profile.getCreatedAt());
    }

    private int clampSize(int size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
