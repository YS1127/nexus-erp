import type { CommonStatus } from './auth'
import type { PageQuery } from './api'

export type PurOrderStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'REJECTED'
  | 'PARTIAL_RECEIVED'
  | 'COMPLETED'
  | 'CANCELLED'

export interface PurSupplier {
  id: number
  tenantId: number
  supplierCode: string
  supplierName: string
  contactName?: string
  phone?: string
  address?: string
  paymentTermsDays?: number
  status: CommonStatus
  createdAt?: string
  updatedAt?: string
}

export interface PurSupplierPayload {
  id?: number
  supplierCode: string
  supplierName: string
  contactName?: string
  phone?: string
  address?: string
  paymentTermsDays?: number
  status: CommonStatus
}

export interface PurSupplierQuery extends PageQuery {
  keyword?: string
  status?: CommonStatus | ''
}

export interface PurOrder {
  id: number
  poNo: string
  supplierId: number
  deptId?: number
  ownerId?: number
  sourceType: 'MANUAL' | 'MRP'
  sourceRefId?: number | null
  totalAmount: number
  status: PurOrderStatus
  expectedDate?: string | null
  approvedBy?: number | null
  approvedAt?: string | null
  remark?: string
  createdAt: string
}

export interface PurOrderItem {
  id: number
  poId: number
  itemId: number
  orderQty: number
  receivedQty: number
  unitPrice: number
  amount: number
}

export interface PurOrderDetailVO {
  order: PurOrder
  items: PurOrderItem[]
}

export interface PurOrderPayload {
  supplierId: number | undefined
  expectedDate?: string | null
  remark?: string
  items: { itemId: number; orderQty: number; unitPrice: number }[]
}

export interface PurOrderQuery extends PageQuery {
  supplierId?: number
  status?: PurOrderStatus | ''
  keyword?: string
}

export interface PurReceipt {
  id: number
  receiptNo: string
  poId: number
  supplierId: number
  deptId?: number
  ownerId?: number
  totalAmount: number
  receivedAt?: string
  remark?: string
  createdAt?: string
}

export interface PurReceiptItem {
  id: number
  receiptId: number
  poItemId: number
  itemId: number
  receiveQty: number
  unitPrice: number
  amount: number
}

export interface PurReceiptDetailVO {
  receipt: PurReceipt
  items: PurReceiptItem[]
}

export interface PurReceiptCreatePayload {
  poId: number
  remark?: string
  items: { poItemId: number; receiveQty: number }[]
}

export interface PurReceiptQuery extends PageQuery {
  supplierId?: number
  poId?: number
  keyword?: string
}

export interface SupplierReconciliationVO {
  supplierId: number
  supplierCode: string
  supplierName: string
  orderCount: number
  totalOrderAmount: number
  receiptCount: number
  totalReceivedAmount: number
  pendingReceiveAmount: number
}
