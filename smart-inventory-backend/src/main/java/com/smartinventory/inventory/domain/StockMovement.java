package com.smartinventory.inventory.domain;

import com.smartinventory.common.persistence.BaseEntity;
import com.smartinventory.identity.domain.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "stock_movement")
public class StockMovement extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_lot_id", nullable = false)
    private StockLot stockLot;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 32)
    private MovementType movementType;

    @Column(name = "quantity_delta", nullable = false)
    private int quantityDelta;

    @Column(name = "repair_delta", nullable = false)
    private int repairDelta;

    @Column(name = "written_off_delta", nullable = false)
    private int writtenOffDelta;

    @Column(name = "exempt_delta", nullable = false)
    private int exemptDelta;

    @Column(name = "document_type", length = 32)
    private String documentType;

    @Column(name = "document_id")
    private Long documentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id")
    private AppUser createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "note", length = 500)
    private String note;

    public StockLot getStockLot() {
        return stockLot;
    }

    public void setStockLot(StockLot stockLot) {
        this.stockLot = stockLot;
    }

    public MovementType getMovementType() {
        return movementType;
    }

    public void setMovementType(MovementType movementType) {
        this.movementType = movementType;
    }

    public int getQuantityDelta() {
        return quantityDelta;
    }

    public void setQuantityDelta(int quantityDelta) {
        this.quantityDelta = quantityDelta;
    }

    public int getRepairDelta() {
        return repairDelta;
    }

    public void setRepairDelta(int repairDelta) {
        this.repairDelta = repairDelta;
    }

    public int getWrittenOffDelta() {
        return writtenOffDelta;
    }

    public void setWrittenOffDelta(int writtenOffDelta) {
        this.writtenOffDelta = writtenOffDelta;
    }

    public int getExemptDelta() {
        return exemptDelta;
    }

    public void setExemptDelta(int exemptDelta) {
        this.exemptDelta = exemptDelta;
    }

    public String getDocumentType() {
        return documentType;
    }

    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    public Long getDocumentId() {
        return documentId;
    }

    public void setDocumentId(Long documentId) {
        this.documentId = documentId;
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(AppUser createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
