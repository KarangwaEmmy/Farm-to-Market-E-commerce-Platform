package com.farmtomarket.farm.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.audit.service.AuditService;
import com.farmtomarket.common.enums.FarmCropStatus;
import com.farmtomarket.common.enums.OwnershipType;
import com.farmtomarket.common.exception.BadRequestException;
import com.farmtomarket.common.exception.ConflictException;
import com.farmtomarket.common.exception.ForbiddenOperationException;
import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.farm.dto.FarmCropRequest;
import com.farmtomarket.farm.dto.FarmCropResponse;
import com.farmtomarket.farm.dto.FarmRequest;
import com.farmtomarket.farm.dto.FarmResponse;
import com.farmtomarket.farm.entity.Crop;
import com.farmtomarket.farm.entity.CropVariety;
import com.farmtomarket.farm.entity.Farm;
import com.farmtomarket.farm.entity.FarmCrop;
import com.farmtomarket.farm.repository.CropRepository;
import com.farmtomarket.farm.repository.CropVarietyRepository;
import com.farmtomarket.farm.repository.FarmCropRepository;
import com.farmtomarket.farm.repository.FarmRepository;
import com.farmtomarket.farmer.entity.FarmerProfile;
import com.farmtomarket.farmer.repository.FarmerProfileRepository;
import com.farmtomarket.listing.repository.ProductListingRepository;

@Service
@RequiredArgsConstructor
public class FarmService {

    private final FarmRepository farmRepository;
    private final FarmerProfileRepository farmerProfileRepository;
    private final FarmCropRepository farmCropRepository;
    private final CropRepository cropRepository;
    private final CropVarietyRepository cropVarietyRepository;
    private final ProductListingRepository listingRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<FarmResponse> listMine(Long userId) {
        FarmerProfile farmer = requireFarmer(userId);
        return farmRepository.findByFarmerIdOrderByNameAsc(farmer.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public FarmResponse create(Long userId, FarmRequest request) {
        FarmerProfile farmer = requireFarmer(userId);
        if (farmRepository.existsByFarmerIdAndNameIgnoreCase(farmer.getId(), request.name().trim())) {
            throw new ConflictException("You already have a farm named '" + request.name().trim() + "'.");
        }
        validateCoordinates(request.latitude(), request.longitude());
        Farm farm = new Farm();
        farm.setFarmer(farmer);
        apply(farm, request);
        farmRepository.save(farm);
        auditService.log(userId, "FARM_CREATE", "Farm", farm.getPublicId().toString(),
                "Farm created: " + farm.getName());
        return toResponse(farm);
    }

    @Transactional(readOnly = true)
    public FarmResponse get(Long userId, boolean admin, UUID publicId) {
        Farm farm = loadFarm(publicId);
        if (!admin && !farm.getFarmer().getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not have access to this farm.");
        }
        return toResponse(farm);
    }

    @Transactional
    public FarmResponse update(Long userId, boolean admin, UUID publicId, FarmRequest request) {
        Farm farm = loadFarm(publicId);
        if (!admin && !farm.getFarmer().getUser().getId().equals(userId)) {
            throw new ForbiddenOperationException("You do not have access to this farm.");
        }
        validateCoordinates(request.latitude(), request.longitude());
        apply(farm, request);
        farmRepository.save(farm);
        auditService.log(userId, "FARM_UPDATE", "Farm", farm.getPublicId().toString(),
                "Farm updated: " + farm.getName());
        return toResponse(farm);
    }

    @Transactional
    public void delete(Long userId, UUID publicId) {
        Farm farm = farmRepository.findByPublicIdAndFarmerUserId(publicId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farm not found for this farmer."));
        if (listingRepository.existsByFarmId(farm.getId())) {
            throw new ConflictException("This farm has listings and cannot be deleted.");
        }
        farmCropRepository.deleteAll(farmCropRepository.findByFarmIdOrderByCreatedAtDesc(farm.getId()));
        farmRepository.delete(farm);
        auditService.log(userId, "FARM_DELETE", "Farm", publicId.toString(),
                "Farm deleted: " + farm.getName());
    }

    @Transactional(readOnly = true)
    public List<FarmCropResponse> listCrops(Long userId, UUID farmPublicId) {
        Farm farm = requireOwnedFarm(userId, farmPublicId);
        return farmCropRepository.findByFarmIdOrderByCreatedAtDesc(farm.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public FarmCropResponse addCrop(Long userId, UUID farmPublicId, FarmCropRequest request) {
        Farm farm = requireOwnedFarm(userId, farmPublicId);
        FarmCrop farmCrop = new FarmCrop();
        farmCrop.setFarm(farm);
        applyCrop(farmCrop, request);
        farmCropRepository.save(farmCrop);
        auditService.log(userId, "FARM_CROP_CREATE", "FarmCrop", farmCrop.getPublicId().toString(),
                "Crop added to farm " + farm.getName());
        return toResponse(farmCrop);
    }

    @Transactional
    public FarmCropResponse updateCrop(Long userId, UUID farmPublicId, UUID cropEntryId,
                                       FarmCropRequest request) {
        Farm farm = requireOwnedFarm(userId, farmPublicId);
        FarmCrop farmCrop = farmCropRepository.findByPublicIdAndFarmId(cropEntryId, farm.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Farm crop not found."));
        applyCrop(farmCrop, request);
        farmCropRepository.save(farmCrop);
        auditService.log(userId, "FARM_CROP_UPDATE", "FarmCrop", farmCrop.getPublicId().toString(),
                "Farm crop updated.");
        return toResponse(farmCrop);
    }

    @Transactional
    public void deleteCrop(Long userId, UUID farmPublicId, UUID cropEntryId) {
        Farm farm = requireOwnedFarm(userId, farmPublicId);
        FarmCrop farmCrop = farmCropRepository.findByPublicIdAndFarmId(cropEntryId, farm.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Farm crop not found."));
        farmCropRepository.delete(farmCrop);
        auditService.log(userId, "FARM_CROP_DELETE", "FarmCrop", cropEntryId.toString(),
                "Farm crop removed.");
    }

    private void apply(Farm farm, FarmRequest request) {
        farm.setName(request.name().trim());
        farm.setDescription(request.description());
        farm.setAddressLine(request.addressLine());
        farm.setDistrict(request.district().trim());
        farm.setSector(request.sector());
        farm.setLatitude(request.latitude());
        farm.setLongitude(request.longitude());
        farm.setSizeHectares(request.sizeHectares());
        farm.setOwnershipType(request.ownershipType() == null ? OwnershipType.OWNED : request.ownershipType());
    }

    private void applyCrop(FarmCrop farmCrop, FarmCropRequest request) {
        Crop crop = cropRepository.findByPublicId(request.cropId())
                .orElseThrow(() -> new ResourceNotFoundException("Crop not found."));
        CropVariety variety = null;
        if (request.varietyId() != null) {
            variety = cropVarietyRepository.findByPublicId(request.varietyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Crop variety not found."));
            if (!variety.getCrop().getId().equals(crop.getId())) {
                throw new BadRequestException("The selected variety does not belong to the selected crop.");
            }
        }
        if (request.plantingDate() != null && request.expectedHarvestDate() != null
                && request.expectedHarvestDate().isBefore(request.plantingDate())) {
            throw new BadRequestException("expectedHarvestDate cannot be before plantingDate.");
        }
        farmCrop.setCrop(crop);
        farmCrop.setVariety(variety);
        farmCrop.setPlantedAreaHectares(request.plantedAreaHectares());
        farmCrop.setPlantingDate(request.plantingDate());
        farmCrop.setExpectedHarvestDate(request.expectedHarvestDate());
        farmCrop.setStatus(request.status() == null ? FarmCropStatus.GROWING : request.status());
        farmCrop.setNotes(request.notes());
    }

    private void validateCoordinates(BigDecimal latitude, BigDecimal longitude) {
        if (latitude != null && (latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(BigDecimal.valueOf(90)) > 0)) {
            throw new BadRequestException("latitude must be between -90 and 90.");
        }
        if (longitude != null && (longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(BigDecimal.valueOf(180)) > 0)) {
            throw new BadRequestException("longitude must be between -180 and 180.");
        }
    }

    private Farm loadFarm(UUID publicId) {
        return farmRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Farm not found."));
    }

    private Farm requireOwnedFarm(Long userId, UUID publicId) {
        return farmRepository.findByPublicIdAndFarmerUserId(publicId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farm not found for this farmer."));
    }

    private FarmerProfile requireFarmer(Long userId) {
        return farmerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenOperationException("A farmer profile is required."));
    }

    private FarmResponse toResponse(Farm farm) {
        FarmerProfile farmer = farm.getFarmer();
        return new FarmResponse(
                farm.getPublicId(),
                farm.getName(),
                farm.getDescription(),
                farm.getAddressLine(),
                farm.getDistrict(),
                farm.getSector(),
                farm.getLatitude(),
                farm.getLongitude(),
                farm.getSizeHectares(),
                farm.getOwnershipType().name(),
                farmer.getPublicId(),
                farmer.getBusinessName(),
                farm.getCreatedAt());
    }

    private FarmCropResponse toResponse(FarmCrop farmCrop) {
        return new FarmCropResponse(
                farmCrop.getPublicId(),
                farmCrop.getCrop().getPublicId(),
                farmCrop.getCrop().getName(),
                farmCrop.getVariety() == null ? null : farmCrop.getVariety().getName(),
                farmCrop.getPlantedAreaHectares(),
                farmCrop.getPlantingDate(),
                farmCrop.getExpectedHarvestDate(),
                farmCrop.getStatus().name(),
                farmCrop.getNotes());
    }
}
