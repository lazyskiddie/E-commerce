package com.ecom.UserService.Services;

import com.ecom.UserService.Repository.UserRepository;
import com.ecom.UserService.dto.Addressdto;
import com.ecom.UserService.dto.UserRequest;
import com.ecom.UserService.dto.UserResponse;
import com.ecom.UserService.exception.DuplicateEmailException;
import com.ecom.UserService.model.Address;
import com.ecom.UserService.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<UserResponse> getalluser() {
        return userRepository.findAll().stream().map(this::mapToUserResponse).toList();
    }

    @Transactional
    public UserResponse addUser(UserRequest userRequest) {
        if (userRepository.existsByEmail(userRequest.getEmail())) {
            throw new DuplicateEmailException(userRequest.getEmail());
        }
        User user = new User();
        updateUserFromRequest(user, userRequest);
        return mapToUserResponse(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public Optional<UserResponse> finduserbyid(Long id) {
        return userRepository.findById(id).map(this::mapToUserResponse);
    }

    @Transactional
    public boolean updateuser(Long id, UserRequest updateUserRequest) {
        if (userRepository.existsByEmailAndIdNot(updateUserRequest.getEmail(), id)) {
            throw new DuplicateEmailException(updateUserRequest.getEmail());
        }
        return userRepository.findById(id).map(existingUser -> {
            updateUserFromRequest(existingUser, updateUserRequest);
            userRepository.save(existingUser);
            return true;
        }).orElse(false);
    }

    private void updateUserFromRequest(User user, UserRequest request) {
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());

        Addressdto dto = request.getAddress();
        if (dto != null) {
            // update the existing address row instead of creating a new one every time
            Address address = user.getAddress() != null ? user.getAddress() : new Address();
            address.setHouseNo(dto.getHouseNo());
            address.setStreet(dto.getStreet());
            address.setCity(dto.getCity());
            address.setState(dto.getState());
            address.setCountry(dto.getCountry());
            address.setZipCode(dto.getZipCode());
            user.setAddress(address);
        }
    }

    private UserResponse mapToUserResponse(User user) {
        UserResponse response = new UserResponse();
        response.setId(String.valueOf(user.getId()));
        response.setUsername(user.getUsername());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole());

        if (user.getAddress() != null) {
            Addressdto a = new Addressdto();
            a.setHouseNo(user.getAddress().getHouseNo());
            a.setStreet(user.getAddress().getStreet());
            a.setCity(user.getAddress().getCity());
            a.setState(user.getAddress().getState());
            a.setCountry(user.getAddress().getCountry());
            a.setZipCode(user.getAddress().getZipCode());
            response.setAddress(a);
        }
        return response;
    }
}
