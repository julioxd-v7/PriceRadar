package com.priceradar.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Column(name = "notification_email", length = 254)
    private String notificationEmail;

    @Column(name = "notify_price_drop", nullable = false)
    private boolean notifyPriceDrop = true;

    @Column(name = "notify_target_reached", nullable = false)
    private boolean notifyTargetReached = true;

    @Column(name = "min_drop_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal minDropPercent = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    /** E-mail efetivo para alertas: o configurado nas preferências ou o de login. */
    public String alertEmail() {
        return notificationEmail != null && !notificationEmail.isBlank() ? notificationEmail : email;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getNotificationEmail() { return notificationEmail; }
    public void setNotificationEmail(String notificationEmail) { this.notificationEmail = notificationEmail; }
    public boolean isNotifyPriceDrop() { return notifyPriceDrop; }
    public void setNotifyPriceDrop(boolean notifyPriceDrop) { this.notifyPriceDrop = notifyPriceDrop; }
    public boolean isNotifyTargetReached() { return notifyTargetReached; }
    public void setNotifyTargetReached(boolean notifyTargetReached) { this.notifyTargetReached = notifyTargetReached; }
    public BigDecimal getMinDropPercent() { return minDropPercent; }
    public void setMinDropPercent(BigDecimal minDropPercent) { this.minDropPercent = minDropPercent; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
