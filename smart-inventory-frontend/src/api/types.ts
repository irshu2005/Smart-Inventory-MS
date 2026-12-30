export type Role = "ADMIN" | "STOREKEEPER" | "AUDITOR";
export interface ApiErrorBody { timestamp?: string; status: number; error?: string; message: string; path?: string; referenceId?: string; }
export interface PageResponse<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number; }
export interface CurrentUser { id: number; username: string; role: Role; mustChangePassword: boolean; }
export interface AccessTokenResponse { accessToken: string; tokenType: string; expiresInSeconds: number; mustChangePassword: boolean; }
export interface Category { id: number; name: string; returnable: boolean; active: boolean; attributes: string[]; lowStockThreshold: number; }
export interface Vendor { id: number; name: string; address: string | null; phone: string | null; active: boolean; }
export interface BranchOffice { id: number; name: string; address: string | null; district: string | null; phone: string | null; active: boolean; }
export interface Unit { id: number; name: string; active: boolean; }
export interface AttributeValueDto { position: number; label?: string; value: string; }
export interface StockLot {
  id: number; name: string; categoryId: number; categoryName: string; vendorId: number; vendorName: string;
  unitId: number; unitName: string; purchaseOrderNo: string; purchaseDate: string;
  rackNo: string | null; partsNumber: string | null; serialNumber: string | null;
  rate: number; originalQuantity: number; onHandQuantity: number; repairQuantity: number;
  writtenOffQuantity: number; exemptQuantity: number; active: boolean; attributes: AttributeValueDto[];
}
export type TransferLineStatus = "OPEN" | "CLOSED";
export interface TransferLine {
  id: number; transferId: number; requestNumber: string; transferDate: string;
  branchOfficeId: number; branchOfficeName: string; stockLotId: number; stockLotName: string;
  categoryId: number; categoryName: string; categoryReturnable: boolean; unitName: string;
  quantity: number; rate: number; outstandingQuantity: number; status: TransferLineStatus;
}
export interface Transfer {
  id: number; requestNumber: string; branchOfficeId: number; branchOfficeName: string;
  transferDate: string; createdById: number; createdByUsername: string; createdAt: string; lines: TransferLine[];
}
export type ReturnCondition = "GOOD" | "NEEDS_REPAIR" | "UNREPAIRABLE" | "EXEMPTION";
export interface ItemReturnLine {
  id: number; transferLineId: number; transferId: number; requestNumber: string;
  branchOfficeId: number; branchOfficeName: string; stockLotId: number; stockLotName: string;
  categoryName: string; unitName: string; quantity: number; condition: ReturnCondition;
}
export interface ItemReturn {
  id: number; returnNumber: string; returnDate: string; createdById: number;
  createdByUsername: string; createdAt: string; lines: ItemReturnLine[];
}
export type MovementType = "RECEIPT" | "TRANSFER_OUT" | "RETURN_GOOD" | "RETURN_REPAIR" | "WRITE_OFF" | "EXEMPTION" | "ADJUSTMENT";
export interface StockMovement {
  id: number; stockLotId: number; stockLotName: string; movementType: MovementType;
  quantityDelta: number; repairDelta: number; writtenOffDelta: number; exemptDelta: number;
  documentType: string | null; documentId: number | null; createdById: number | null;
  createdByUsername: string | null; createdAt: string; note: string | null;
}
export interface AuditEvent {
  id: number; actorUserId: number | null; actorUsername: string | null; action: string;
  entityType: string; entityId: number | null; createdAt: string; ipAddress: string | null; detail: string | null;
}
export interface LowStockItem { stockLotId: number; name: string; categoryName: string; unitName: string; onHandQuantity: number; threshold: number; }
export interface DashboardData {
  totalStockLots: number; activeStockLots: number; totalOnHandQuantity: number; totalRepairQuantity: number;
  totalWrittenOffQuantity: number; totalExemptQuantity: number; totalOnHandValue: number;
  activeCategories: number; activeVendors: number; activeBranchOffices: number; openTransferLines: number;
  totalTransfers: number; totalReturns: number; lowStockItems: LowStockItem[]; recentMovements: StockMovement[];
}
export interface ManagedUser {
  id: number; username: string; role: Role; active: boolean; mustChangePassword: boolean;
  failedAttemptCount: number; lockedUntil: string | null; lastLoginAt: string | null; createdAt: string; updatedAt: string;
}
