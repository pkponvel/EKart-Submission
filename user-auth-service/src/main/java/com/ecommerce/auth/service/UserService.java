package com.ecommerce.auth.service;

import com.ecommerce.auth.domain.entity.Address;
import com.ecommerce.auth.domain.entity.User;
import com.ecommerce.auth.domain.entity.UserProfile;
import com.ecommerce.auth.dto.request.AddressRequest;
import com.ecommerce.auth.dto.request.UpdateProfileRequest;
import com.ecommerce.auth.dto.response.AddressResponse;
import com.ecommerce.auth.dto.response.UserResponse;
import com.ecommerce.auth.exception.ResourceNotFoundException;
import com.ecommerce.auth.mapper.UserMapper;
import com.ecommerce.auth.repository.AddressRepository;
import com.ecommerce.auth.repository.UserProfileRepository;
import com.ecommerce.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final AddressRepository addressRepository;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository,
                       UserProfileRepository userProfileRepository,
                       AddressRepository addressRepository,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.addressRepository = addressRepository;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String userId) {
        User user = userRepository.findByIdWithProfile(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        return userMapper.toUserResponse(user);
    }

    @Transactional
    public UserResponse updateProfile(String userId, UpdateProfileRequest request) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user: " + userId));

        if (request.firstName() != null) profile.setFirstName(request.firstName());
        if (request.lastName() != null) profile.setLastName(request.lastName());
        if (request.phoneNumber() != null) profile.setPhoneNumber(request.phoneNumber());
        if (request.dateOfBirth() != null) profile.setDateOfBirth(request.dateOfBirth());
        if (request.gender() != null) profile.setGender(request.gender());
        if (request.profileImageUrl() != null) profile.setProfileImageUrl(request.profileImageUrl());

        userProfileRepository.save(profile);

        User user = userRepository.findByIdWithProfile(userId).orElseThrow();
        return userMapper.toUserResponse(user);
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> getAddresses(String userId) {
        return addressRepository.findByUserId(userId).stream()
                .map(userMapper::toAddressResponse)
                .toList();
    }

    @Transactional
    public AddressResponse addAddress(String userId, AddressRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        // If this address is default, clear other defaults
        if (request.isDefault()) {
            addressRepository.findByUserIdAndIsDefaultTrue(userId)
                    .ifPresent(existing -> {
                        existing.setDefault(false);
                        addressRepository.save(existing);
                    });
        }

        Address address = userMapper.toAddress(request, user);
        addressRepository.save(address);
        return userMapper.toAddressResponse(address);
    }

    @Transactional
    public AddressResponse updateAddress(String userId, String addressId, AddressRequest request) {
        Address address = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found: " + addressId));

        if (request.isDefault()) {
            addressRepository.findByUserIdAndIsDefaultTrue(userId)
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(addressId)) {
                            existing.setDefault(false);
                            addressRepository.save(existing);
                        }
                    });
        }

        address.setType(request.type());
        address.setLine1(request.line1());
        address.setLine2(request.line2());
        address.setCity(request.city());
        address.setState(request.state());
        address.setPostalCode(request.postalCode());
        address.setCountry(request.country());
        address.setDefault(request.isDefault());

        addressRepository.save(address);
        return userMapper.toAddressResponse(address);
    }

    @Transactional
    public void deleteAddress(String userId, String addressId) {
        Address address = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found: " + addressId));
        addressRepository.delete(address);
    }
}
