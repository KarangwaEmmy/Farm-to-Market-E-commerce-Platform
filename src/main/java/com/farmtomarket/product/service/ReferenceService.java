package com.farmtomarket.product.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.farm.dto.CropResponse;
import com.farmtomarket.farm.dto.CropVarietyResponse;
import com.farmtomarket.farm.entity.Crop;
import com.farmtomarket.farm.entity.CropVariety;
import com.farmtomarket.farm.repository.CropRepository;
import com.farmtomarket.farm.repository.CropVarietyRepository;
import com.farmtomarket.product.dto.CurrencyResponse;
import com.farmtomarket.product.dto.MeasurementUnitResponse;
import com.farmtomarket.product.dto.ProductGradeResponse;
import com.farmtomarket.product.repository.CurrencyRepository;
import com.farmtomarket.product.repository.MeasurementUnitRepository;
import com.farmtomarket.product.repository.ProductGradeRepository;

@Service
@RequiredArgsConstructor
public class ReferenceService {

    private final MeasurementUnitRepository unitRepository;
    private final ProductGradeRepository gradeRepository;
    private final CurrencyRepository currencyRepository;
    private final CropRepository cropRepository;
    private final CropVarietyRepository cropVarietyRepository;

    @Transactional(readOnly = true)
    public List<MeasurementUnitResponse> units() {
        return unitRepository.findAllByActiveTrueOrderByIdAsc().stream()
                .map(unit -> new MeasurementUnitResponse(unit.getId(), unit.getCode(), unit.getLabel()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductGradeResponse> grades() {
        return gradeRepository.findAllByOrderBySortOrderAsc().stream()
                .map(grade -> new ProductGradeResponse(grade.getId(), grade.getCode(), grade.getLabel()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CurrencyResponse> currencies() {
        return currencyRepository.findAllByOrderByCodeAsc().stream()
                .map(currency -> new CurrencyResponse(currency.getCode(), currency.getName(),
                        currency.getSymbol()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CropResponse> crops() {
        Map<Long, List<CropVariety>> varietiesByCrop = cropVarietyRepository.findAllByOrderByNameAsc().stream()
                .collect(Collectors.groupingBy(variety -> variety.getCrop().getId()));
        List<Crop> crops = cropRepository.findAllByOrderByNameAsc();
        return crops.stream()
                .map(crop -> new CropResponse(
                        crop.getPublicId(),
                        crop.getName(),
                        crop.getDescription(),
                        varietiesByCrop.getOrDefault(crop.getId(), List.of()).stream()
                                .map(variety -> new CropVarietyResponse(variety.getPublicId(), variety.getName()))
                                .toList()))
                .toList();
    }
}
