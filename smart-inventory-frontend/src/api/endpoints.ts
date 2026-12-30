import { apiDownloadBlob, apiFetch, buildQuery, ensureCsrfToken, setAccessToken } from "./client";
import type {
  AccessTokenResponse, AuditEvent, BranchOffice, Category, CurrentUser, DashboardData,
  ItemReturn, ManagedUser, PageResponse, ReturnCondition, Role, StockLot, StockMovement,
  Transfer, TransferLine, Unit, Vendor,
} from "./types";
const BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/$/, "");
export const authApi = {
  async login(username: string, password: string): Promise<AccessTokenResponse> {
    const data = await apiFetch<AccessTokenResponse>("/api/v1/auth/login", { method: "POST", body: JSON.stringify({ username, password }) }, false);
    setAccessToken(data.accessToken);
    return data;
  },
  me: () => apiFetch<CurrentUser>("/api/v1/auth/me"),
  async logout(): Promise<void> {
    const xsrf = await ensureCsrfToken();
    await fetch(BASE_URL + "/api/v1/auth/logout", { method: "POST", credentials: "include", headers: { "X-XSRF-TOKEN": xsrf } });
    setAccessToken(null);
  },
  changePassword: (currentPassword: string, newPassword: string) =>
    apiFetch<void>("/api/v1/auth/change-password", { method: "POST", body: JSON.stringify({ currentPassword, newPassword }) }),
};
export const categoryApi = {
  list: (p: { page?: number; size?: number; query?: string; active?: boolean } = {}) => apiFetch<PageResponse<Category>>("/api/v1/categories" + buildQuery(p)),
  create: (b: { name: string; returnable: boolean; lowStockThreshold?: number; attributes: string[] }) => apiFetch<Category>("/api/v1/categories", { method: "POST", body: JSON.stringify(b) }),
  update: (id: number, b: { name: string; returnable: boolean; lowStockThreshold?: number; attributes: string[] }) => apiFetch<Category>("/api/v1/categories/" + id, { method: "PUT", body: JSON.stringify(b) }),
  activate: (id: number) => apiFetch<Category>("/api/v1/categories/" + id + "/activate", { method: "POST" }),
  deactivate: (id: number) => apiFetch<Category>("/api/v1/categories/" + id + "/deactivate", { method: "POST" }),
};
export const vendorApi = {
  list: (p: { page?: number; size?: number; query?: string; active?: boolean } = {}) => apiFetch<PageResponse<Vendor>>("/api/v1/vendors" + buildQuery(p)),
  create: (b: { name: string; address?: string; phone?: string }) => apiFetch<Vendor>("/api/v1/vendors", { method: "POST", body: JSON.stringify(b) }),
  update: (id: number, b: { name: string; address?: string; phone?: string }) => apiFetch<Vendor>("/api/v1/vendors/" + id, { method: "PUT", body: JSON.stringify(b) }),
  activate: (id: number) => apiFetch<Vendor>("/api/v1/vendors/" + id + "/activate", { method: "POST" }),
  deactivate: (id: number) => apiFetch<Vendor>("/api/v1/vendors/" + id + "/deactivate", { method: "POST" }),
};
export const branchApi = {
  list: (p: { page?: number; size?: number; query?: string; active?: boolean } = {}) => apiFetch<PageResponse<BranchOffice>>("/api/v1/branch-offices" + buildQuery(p)),
  create: (b: { name: string; address?: string; district?: string; phone?: string }) => apiFetch<BranchOffice>("/api/v1/branch-offices", { method: "POST", body: JSON.stringify(b) }),
  update: (id: number, b: { name: string; address?: string; district?: string; phone?: string }) => apiFetch<BranchOffice>("/api/v1/branch-offices/" + id, { method: "PUT", body: JSON.stringify(b) }),
  activate: (id: number) => apiFetch<BranchOffice>("/api/v1/branch-offices/" + id + "/activate", { method: "POST" }),
  deactivate: (id: number) => apiFetch<BranchOffice>("/api/v1/branch-offices/" + id + "/deactivate", { method: "POST" }),
};
export const unitApi = {
  list: (p: { page?: number; size?: number; query?: string; active?: boolean } = {}) => apiFetch<PageResponse<Unit>>("/api/v1/units" + buildQuery(p)),
  create: (b: { name: string }) => apiFetch<Unit>("/api/v1/units", { method: "POST", body: JSON.stringify(b) }),
  update: (id: number, b: { name: string }) => apiFetch<Unit>("/api/v1/units/" + id, { method: "PUT", body: JSON.stringify(b) }),
  activate: (id: number) => apiFetch<Unit>("/api/v1/units/" + id + "/activate", { method: "POST" }),
  deactivate: (id: number) => apiFetch<Unit>("/api/v1/units/" + id + "/deactivate", { method: "POST" }),
};
export interface StockLotPayload {
  name: string; categoryId: number; vendorId: number; unitId: number; purchaseOrderNo: string; purchaseDate: string;
  rackNo?: string; partsNumber?: string; serialNumber?: string; rate: number; quantity: number;
  attributes: { position: number; value: string }[];
}
export const stockLotApi = {
  list: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiFetch<PageResponse<StockLot>>("/api/v1/stock-lots" + buildQuery(p)),
  create: (b: StockLotPayload) => apiFetch<StockLot>("/api/v1/stock-lots", { method: "POST", body: JSON.stringify(b) }),
  update: (id: number, b: StockLotPayload) => apiFetch<StockLot>("/api/v1/stock-lots/" + id, { method: "PUT", body: JSON.stringify(b) }),
  exportXlsx: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiDownloadBlob("/api/v1/stock-lots/export" + buildQuery(p)),
};
export const transferApi = {
  list: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiFetch<PageResponse<Transfer>>("/api/v1/transfers" + buildQuery(p)),
  openLines: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiFetch<PageResponse<TransferLine>>("/api/v1/transfers/open-lines" + buildQuery(p)),
  create: (b: { requestNumber: string; branchOfficeId: number; transferDate: string; lines: { stockLotId: number; quantity: number }[] }) =>
    apiFetch<Transfer>("/api/v1/transfers", { method: "POST", body: JSON.stringify(b) }),
  movements: (id: number) => apiFetch<StockMovement[]>("/api/v1/transfers/" + id + "/movements"),
  exportXlsx: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiDownloadBlob("/api/v1/transfers/export" + buildQuery(p)),
};
export const returnApi = {
  list: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiFetch<PageResponse<ItemReturn>>("/api/v1/returns" + buildQuery(p)),
  create: (b: { returnNumber: string; returnDate: string; lines: { transferLineId: number; quantity: number; condition: ReturnCondition }[] }) =>
    apiFetch<ItemReturn>("/api/v1/returns", { method: "POST", body: JSON.stringify(b) }),
  exportXlsx: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiDownloadBlob("/api/v1/returns/export" + buildQuery(p)),
};
export const movementApi = {
  list: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiFetch<PageResponse<StockMovement>>("/api/v1/stock-movements" + buildQuery(p)),
};
export const auditApi = {
  list: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiFetch<PageResponse<AuditEvent>>("/api/v1/audit-events" + buildQuery(p)),
};
export const reportApi = {
  dashboard: () => apiFetch<DashboardData>("/api/v1/reports/dashboard"),
};
export const userApi = {
  list: (p: Record<string, string | number | boolean | undefined | null> = {}) => apiFetch<PageResponse<ManagedUser>>("/api/v1/users" + buildQuery(p)),
  create: (b: { username: string; password: string; role: Role; mustChangePassword: boolean }) => apiFetch<ManagedUser>("/api/v1/users", { method: "POST", body: JSON.stringify(b) }),
  update: (id: number, b: { role: Role; active: boolean }) => apiFetch<ManagedUser>("/api/v1/users/" + id, { method: "PUT", body: JSON.stringify(b) }),
  resetPassword: (id: number, newPassword: string) => apiFetch<ManagedUser>("/api/v1/users/" + id + "/reset-password", { method: "POST", body: JSON.stringify({ newPassword }) }),
  unlock: (id: number) => apiFetch<ManagedUser>("/api/v1/users/" + id + "/unlock", { method: "POST" }),
  activate: (id: number) => apiFetch<ManagedUser>("/api/v1/users/" + id + "/activate", { method: "POST" }),
  deactivate: (id: number) => apiFetch<ManagedUser>("/api/v1/users/" + id + "/deactivate", { method: "POST" }),
};
