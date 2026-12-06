package vn.edu.ktx.dms.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "utility_readings")
@Getter
@Setter
public class UtilityReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reading_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Enumerated(EnumType.STRING)
    @Column(name = "utility_type", nullable = false, length = 20)
    private UtilityType utilityType;

    @Column(name = "billing_period", nullable = false, length = 7)
    private String billingPeriod;

    @Column(name = "previous_index", nullable = false, precision = 12, scale = 2)
    private BigDecimal previousIndex;

    @Column(name = "current_index", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentIndex;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by", nullable = false)
    private Account recordedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public BigDecimal consumption() {
        return currentIndex.subtract(previousIndex);
    }

    public BigDecimal totalAmount() {
        return consumption().multiply(unitPrice);
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
