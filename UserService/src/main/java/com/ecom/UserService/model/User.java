package com.ecom.UserService.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"))
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String username;

    // BCrypt hash, never the raw password. Excluded from toString so it can't leak into logs.
    @Column(nullable = false)
    @ToString.Exclude
    private String password;

    @Column(nullable = false)
    private String email;

    // stored as text ("Customer"), not as an ordinal that breaks when the enum is reordered
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role = UserRole.Customer;

    // if the user is deleted the address is deleted too
    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "address_id", referencedColumnName = "id")
    private Address address;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}

