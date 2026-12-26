import type { CommonStatus } from './auth'
import type { PageQuery } from './api'

export type SalOrderStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'REJECTED'
  | 'PARTIAL_SHIPPED'
  | 'SHIPPED'
  | 'COMPLETED'
  | 'CANCELLED'

export type SalShipmentStatus = 'SHIPPED' | 'SIGNED'

export type SalReturnStatus = 'DRAFT' | 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED'

export interface SalCustomer {
  id: number
  tenantId?: number
  customerCode: string
  customerName: string
  region?: string
  contactName?: string
  phone?: string
  address?: string
  creditDays?: number
  status: CommonStatus
  createdAt?: string
  updatedAt?: string
}

export interface SalCustomerPayload {
  id?: number
  customerCode: string
  customerName: string
  region?: string
  contactName?: string
  phone?: string
  address?: string
  creditDays?: number
  status: CommonStatus
}

export interface SalCustomerQuery extends PageQuery {
  region?: string
  keyword?: string
  status?: CommonStatus | ''
}

export interface SalOrder {
  id: number
  soNo: string
  customerId: number
  deptId?: number
  ownerId?: number
  channel?: string
  externalOrderNo?: string
  regionSnapshot?: string
  totalAmount: number
  totalCostSnapshot?: number
  status: SalOrderStatus
  orderDate?: string | null
  dueDate?: string | null
  approvedBy?: number | null
  approvedAt?: string | null
  remark?: string
  createdAt: string
}

export interface SalOrderItem {
  id: number
  soId: number
  itemId: number
  orderQty: number
  lockedQty: number
  shippedQty: number
  returnedQty: number
  unitPrice: number
  unitCostSnapshot?: number
  amount: number
}

export interface SalOrderDetailVO {
  order: SalOrder
  items: SalOrderItem[]
}

export interface SalOrderPayload {
  customerId: number | undefined
  orderDate?: string | null
  dueDate?: string | null
  remark?: string
  items: { itemId: number; orderQty: number; unitPrice: number }[]
}

export interface SalOrderQuery extends PageQuery {
  customerId?: number
  status?: SalOrderStatus | ''
  keyword?: string
}

export interface SalShipment {
  id: number
  shipmentNo: string
  soId: number
  customerId: number
  carrier?: string
  trackingNo?: string
  totalAmount: number
  shippedAt?: string
  signedAt?: string | null
  status: SalShipmentStatus
  remark?: string
  createdAt?: string
}

export interface SalShipmentItem {
  id: number
  shipmentId: number
  soItemId: number
  itemId: number
  shipQty: number
  unitPrice: number
  unitCostSnapshot?: number
  amount: number
}

export interface SalShipmentDetailVO {
  shipment: SalShipment
  items: SalShipmentItem[]
}

export interface SalShipmentCreatePayload {
  soId: number
  carrier?: string
  trackingNo?: string
  remark?: string
  items: { soItemId: number; shipQty: number }[]
}

export interface SalShipmentQuery extends PageQuery {
  customerId?: number
  soId?: number
  status?: SalShipmentStatus | ''
  keyword?: string
}

export interface SalReturn {
  id: number
  returnNo: string
  soId: number
  customerId: number
  totalAmount: number
  reason?: string
  status: SalReturnStatus
  approvedAt?: string | null
  createdAt: string
}

export interface SalReturnItem {
  id: number
  returnId: number
  soItemId: number
  itemId: number
  returnQty: number
  unitPrice: number
  amount: number
}

export interface SalReturnDetailVO {
  salesReturn: SalReturn
  items: SalReturnItem[]
}

export interface SalReturnCreatePayload {
  soId: number
  reason?: string
  items: { soItemId: number; returnQty: number }[]
}

export interface SalReturnQuery extends PageQuery {
  customerId?: number
  soId?: number
  status?: SalReturnStatus | ''
  keyword?: string
}
