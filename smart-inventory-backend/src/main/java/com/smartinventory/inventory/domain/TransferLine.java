package com.smartinventory.inventory.domain;

import com.smartinventory.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "transfer_line")
public class TransferLine extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transfer_id", nullable = false)
    private Transfer transfer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_lot_id", nullable = false)
    private StockLot stockLot;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "rate", nullable = false, precision = 14, scale = 2)
    private BigDecimal rate;

    @Column(name = "outstanding_quantity", nullable = false)
    private int outstandingQuantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private TransferLineStatus status;

    public Transfer getTransfer() {
        return transfer;
    }

    public void setTransfer(Transfer transfer) {
        this.transfer = transfer;
    }

    public StockLot getStockLot() {
        return stockLot;
    }

    public void setStockLot(StockLot stockLot) {
        this.stockLot = stockLot;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public void setRate(BigDecimal rate) {
        this.rate = rate;
    }

    public int getOutstandingQuantity() {
        return outstandingQuantity;
    }

    public void setOutstandingQuantity(int outstandingQuantity) {
        this.outstandingQuantity = outstandingQuantity;
    }

    public TransferLineStatus getStatus() {
        return status;
    }

    public void setStatus(TransferLineStatus status) {
        this.status = status;
    }
}
