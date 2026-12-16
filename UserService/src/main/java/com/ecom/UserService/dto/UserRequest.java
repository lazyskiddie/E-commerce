package com.ecom.UserService.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserRequest {
    @NotBlank(message = "Please enter the user name")
    private String username;

    @NotBlank(message = "Please enter the password")
    @Size(min = 8, message = "Password must be at least 8 characters")
    private String password;

    @NotBlank(message = "Please enter the email")
    @Email(message = "Email is not valid")
    private String email;

    @Valid
    private Addressdto address;
}