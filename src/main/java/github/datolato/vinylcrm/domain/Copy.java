package github.datolato.vinylcrm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Физический экземпляр пластинки в коллекции. */
@Entity
@Table(name = "copies")
public class Copy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Владелец копии. Nullable только для копий, добавленных до авторизации. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_id", nullable = false)
    private Release release;

    private String barcode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CopyStatus status = CopyStatus.owned;

    @Column(name = "condition_media")
    private String conditionMedia;

    @Column(name = "condition_sleeve")
    private String conditionSleeve;

    @Column(nullable = false)
    private boolean digitized = false;

    @Column(name = "digitized_at")
    private Instant digitizedAt;

    private String shelf;

    private String notes;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "purchase_price", precision = 10, scale = 2)
    private BigDecimal purchasePrice;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Long getId() { return id; }

    public User getUser() { return user; }

    public void setUser(User user) { this.user = user; }
    public Release getRelease() { return release; }
    public void setRelease(Release r) { this.release = r; }
    public String getBarcode() { return barcode; }
    public void setBarcode(String v) { this.barcode = v; }
    public CopyStatus getStatus() { return status; }
    public void setStatus(CopyStatus v) { this.status = v; }
    public String getConditionMedia() { return conditionMedia; }
    public void setConditionMedia(String v) { this.conditionMedia = v; }
    public String getConditionSleeve() { return conditionSleeve; }
    public void setConditionSleeve(String v) { this.conditionSleeve = v; }
    public boolean isDigitized() { return digitized; }
    public void setDigitized(boolean v) { this.digitized = v; }
    public Instant getDigitizedAt() { return digitizedAt; }
    public void setDigitizedAt(Instant v) { this.digitizedAt = v; }
    public String getShelf() { return shelf; }
    public void setShelf(String v) { this.shelf = v; }
    public String getNotes() { return notes; }
    public void setNotes(String v) { this.notes = v; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate v) { this.purchaseDate = v; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal v) { this.purchasePrice = v; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant v) { this.updatedAt = v; }
}
