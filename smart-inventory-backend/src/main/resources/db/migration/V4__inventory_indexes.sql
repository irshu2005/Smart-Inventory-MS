CREATE INDEX idx_transfer_date ON transfer (transfer_date);
CREATE INDEX idx_transfer_branch_office ON transfer (branch_office_id);
CREATE INDEX idx_transfer_line_transfer ON transfer_line (transfer_id);
CREATE INDEX idx_transfer_line_status ON transfer_line (status);
CREATE INDEX idx_item_return_date ON item_return (return_date);
CREATE INDEX idx_item_return_line_return ON item_return_line (item_return_id);
CREATE INDEX idx_stock_movement_type_created ON stock_movement (movement_type, created_at);
CREATE INDEX idx_audit_event_entity ON audit_event (entity_type, entity_id);