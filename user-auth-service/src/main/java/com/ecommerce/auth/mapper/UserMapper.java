package com.ecommerce.auth.mapper;

import com.ecommerce.auth.domain.entity.Address;
import com.ecommerce.auth.domain.entity.User;
import com.ecommerce.auth.domain.entity.UserProfile;
import com.ecommerce.auth.dto.request.AddressRequest;
import com.ecommerce.auth.dto.response.AddressResponse;
import com.ecommerce.auth.dto.response.UserResponse;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class UserMapper {

    public UserResponse toUserResponse(User user) {
        UserProfile profile = user.getProfile();
        List<String> roles = user.getUserRoles() != null
                ? user.getUserRoles().stream().map(ur -> ur.getRole().getName()).toList()
                : Collections.emptyList();

        return new UserResponse(
                user.getId(),
                user.getEmail(),
                profile != null ? profile.getFirstName() : null,
                profile != null ? profile.getLastName() : null,
                profile != null ? profile.getPhoneNumber() : null,
                profile != null ? profile.getProfileImageUrl() : null,
                user.getStatus().name(),
                user.isEmailVerified(),
                roles,
                user.getCreatedAt()
        );
    }

    public AddressResponse toAddressResponse(Address address) {
        return new AddressResponse(
                address.getId(),
                address.getType().name(),
                address.getLine1(),
                address.getLine2(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry(),
                address.isDefault()
        );
    }

    public Address toAddress(AddressRequest request, User user) {
        return Address.builder()
                .user(user)
                .type(request.type())
                .line1(request.line1())
                .line2(request.line2())
                .city(request.city())
                .state(request.state())
                .postalCode(request.postalCode())
                .country(request.country())
                .isDefault(request.isDefault())
                .build();
    }
}
