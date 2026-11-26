package com.farmtomarket.user.service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmtomarket.common.exception.ResourceNotFoundException;
import com.farmtomarket.user.dto.AddressRequest;
import com.farmtomarket.user.dto.AddressResponse;
import com.farmtomarket.user.entity.UserAddress;
import com.farmtomarket.user.repository.UserAddressRepository;
import com.farmtomarket.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final UserAddressRepository addressRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<AddressResponse> list(Long userId) {
        return addressRepository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(userId)
                .stream().map(AddressRequest::toResponse).toList();
    }

    @Transactional
    public AddressResponse create(Long userId, AddressRequest request) {
        List<UserAddress> existing = addressRepository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(userId);
        boolean makeDefault = Boolean.TRUE.equals(request.defaultAddress()) || existing.isEmpty();
        if (makeDefault) {
            existing.forEach(address -> address.setDefaultAddress(false));
        }

        UserAddress address = new UserAddress();
        address.setUser(userRepository.getReferenceById(userId));
        apply(address, request);
        address.setDefaultAddress(makeDefault);
        addressRepository.save(address);
        return AddressRequest.toResponse(address);
    }

    @Transactional
    public AddressResponse update(Long userId, UUID publicId, AddressRequest request) {
        UserAddress address = addressRepository.findByPublicIdAndUserId(publicId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found."));
        if (Boolean.TRUE.equals(request.defaultAddress()) && !address.isDefaultAddress()) {
            addressRepository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(userId)
                    .forEach(other -> other.setDefaultAddress(false));
            address.setDefaultAddress(true);
        }
        apply(address, request);
        return AddressRequest.toResponse(address);
    }

    @Transactional
    public void delete(Long userId, UUID publicId) {
        UserAddress address = addressRepository.findByPublicIdAndUserId(publicId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found."));
        boolean wasDefault = address.isDefaultAddress();
        addressRepository.delete(address);
        if (wasDefault) {
            addressRepository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(userId).stream()
                    .findFirst()
                    .ifPresent(next -> next.setDefaultAddress(true));
        }
    }

    @Transactional
    public AddressResponse setDefault(Long userId, UUID publicId) {
        UserAddress address = addressRepository.findByPublicIdAndUserId(publicId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found."));
        addressRepository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(userId)
                .forEach(other -> other.setDefaultAddress(false));
        address.setDefaultAddress(true);
        return AddressRequest.toResponse(address);
    }

    private void apply(UserAddress address, AddressRequest request) {
        address.setLabel(request.label().trim());
        address.setRecipientName(request.recipientName().trim());
        address.setPhone(request.phone().trim());
        address.setLine1(request.line1().trim());
        address.setLine2(request.line2());
        address.setDistrict(request.district().trim());
        address.setSector(request.sector() == null ? null : request.sector().trim());
    }
}
