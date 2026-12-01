package org.javigamer.user;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "user_accounts")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(nullable = false, updatable = false)
    private Long id;

    @NotBlank
    @Size(max = 80)
    @Column(nullable = false, unique = true, length = 80)
    private String username;

    @Column(name = "legacy_email", length = 254)
    private String legacyEmail;

    @NotBlank
    @Column(name = "email_ciphertext", length = 2048)
    private String emailCiphertext;

    @NotBlank
    @Column(name = "email_lookup_hash", unique = true, length = 64)
    private String emailLookupHash;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @NotBlank
    @Column(nullable = false)
    private String password;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected UserAccount() {
    }

    public UserAccount(String username, EmailAddressProtector.ProtectedEmail protectedEmail, String password, Role role) {
        this.username = username;
        setEmailProtection(protectedEmail);
        this.password = password;
        this.role = role;
    }

    @jakarta.persistence.PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @jakarta.persistence.PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmailCiphertext() {
        return emailCiphertext;
    }

    public String getEmailLookupHash() {
        return emailLookupHash;
    }

    public String getLegacyEmail() {
        return legacyEmail;
    }

    public void setEmailProtection(EmailAddressProtector.ProtectedEmail protectedEmail) {
        emailCiphertext = protectedEmail.ciphertext();
        emailLookupHash = protectedEmail.lookupHash();
    }

    public void clearLegacyEmail() {
        legacyEmail = null;
    }

    public LocalDateTime getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public void markEmailVerified(LocalDateTime verifiedAt) {
        emailVerifiedAt = verifiedAt;
    }

    public void clearEmailVerification() {
        emailVerifiedAt = null;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
