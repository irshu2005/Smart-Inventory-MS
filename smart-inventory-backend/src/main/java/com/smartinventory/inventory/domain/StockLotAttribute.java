package com.smartinventory.inventory.domain;

import com.smartinventory.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "stock_lot_attribute",
        uniqueConstraints = @UniqueConstraint(name = "uk_stock_lot_attribute_position", columnNames = {"stock_lot_id", "position"})
)
public class StockLotAttribute extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_lot_id", nullable = false)
    private StockLot stockLot;

    @Column(name = "position", nullable = false)
    private int position;

    @Column(name = "attribute_value", nullable = false, length = 255)
    private String attributeValue;

    public StockLot getStockLot() {
        return stockLot;
    }

    public void setStockLot(StockLot stockLot) {
        this.stockLot = stockLot;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public String getAttributeValue() {
        return attributeValue;
    }

    public void setAttributeValue(String attributeValue) {
        this.attributeValue = attributeValue;
    }
}
