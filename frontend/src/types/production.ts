import type { CommonStatus } from './auth'
import type { PageQuery } from './api'
import type { ItemType } from './inventory'

export type ProdPlanStatus =
  | 'DRAFT'
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'REJECTED'
  | 'RELEASED'
  | 'COMPLETED'
  | 'CANCELLED'

export type WorkOrderStatus =
  | 'DRAFT'
  | 'RELEASED'
  | 'IN_PROGRESS'
  | 'PAUSED'
  | 'QC_PENDING'
  | 'COMPLETED'
  | 'CANCELLED'

export type ExceptionSeverity = 'INFO' | 'WARN' | 'CRITICAL'

// 6.1 BOM
export interface ProdBom {
  id: number
  bomCode: string
  productItemId: number
  versionNo: string
  isDefault: boolean
  status: CommonStatus
  remark?: string
  createdAt?: string
  updatedAt?: string
}

export interface ProdBomItem {
  id?: number
  bomId?: number
  materialItemId: number
  qtyPerUnit: number
  scrapRate: number
  sortOrder: number
}

export interface ProdBomDetailVO {
  bom: ProdBom
  items: ProdBomItem[]
}

export interface ProdBomPayload {
  bomCode: string
  productItemId: number | undefined
  versionNo: string
  isDefault: boolean
  status: CommonStatus
  remark?: string
  items: { materialItemId: number; qtyPerUnit: number; scrapRate: number; sortOrder: number }[]
}

export interface ProdBomQuery extends PageQuery {
  productItemId?: number
  keyword?: string
  status?: CommonStatus | ''
}

export interface BomTreeNodeVO {
  itemId: number
  itemCode: string
  itemName: string
  itemType: ItemType
  unit: string
  qtyPerUnit: number
  scrapRate: number
  level: number
  children?: BomTreeNodeVO[]
}

// 6.2 Production Plan & MRP
export interface ProdPlan {
  id: number
  planNo: string
  salesOrderId?: number | null
  deptId?: number
  ownerId?: number
  startDate?: string | null
  dueDate?: string | null
  status: ProdPlanStatus
  approvedBy?: number | null
  approvedAt?: string | null
  remark?: string
  createdAt: string
}

export interface ProdPlanItem {
  id: number
  planId: number
  productItemId: number
  planQty: number
  completedQty: number
}

export interface ProdPlanDetailVO {
  plan: ProdPlan
  items: ProdPlanItem[]
}

export interface ProdPlanCreatePayload {
  salesOrderId?: number | null
  startDate?: string | null
  dueDate?: string | null
  remark?: string
  items: { productItemId: number; planQty: number }[]
}

export interface ProdPlanQuery extends PageQuery {
  status?: ProdPlanStatus | ''
  keyword?: string
}

export interface MrpResultVO {
  planId: number
  workOrderIds: number[]
  purchaseOrderIds: number[]
  rawMaterialShortages: Record<string, number>
}

// 6.3 Work Order
export interface ProdWorkOrder {
  id: number
  woNo: string
  planId?: number | null
  parentWoId?: number | null
  productItemId: number
  bomId?: number | null
  workshopId?: number | null
  lineId?: number | null
  equipmentId?: number | null
  deptId?: number
  ownerId?: number
  planQty: number
  qualifiedQty: number
  scrapQty: number
  standardUnitCostSnapshot?: number
  status: WorkOrderStatus
  startedAt?: string | null
  completedAt?: string | null
  createdAt: string
}

export interface ProdWorkOrderMaterial {
  id: number
  woId: number
  materialItemId: number
  requiredQty: number
  pickedQty: number
  unitCostSnapshot?: number
}

export interface ProdProcessLog {
  id: number
  woId: number
  stageName: string
  operatorId?: number
  outputQty: number
  remark?: string
  loggedAt?: string
  createdAt?: string
}

export interface ProdException {
  id: number
  woId: number
  equipmentId?: number | null
  source: 'MANUAL' | 'IOT_ALERT'
  severity: ExceptionSeverity
  exceptionType: string
  description: string
  status: 'OPEN' | 'RESOLVED'
  resolvedBy?: number | null
  resolvedAt?: string | null
  resolutionNote?: string | null
  createdAt?: string
}

export interface ProdQcRecord {
  id: number
  qcNo: string
  woId: number
  inspectorId?: number
  inspectedQty: number
  qualifiedQty: number
  scrapQty: number
  defectReason?: string
  inspectedAt?: string
  createdAt?: string
}

export interface WorkOrderDetailVO {
  workOrder: ProdWorkOrder
  materials: ProdWorkOrderMaterial[]
  processLogs: ProdProcessLog[]
  exceptions: ProdException[]
  qcRecords: ProdQcRecord[]
}

export interface WorkOrderQuery extends PageQuery {
  planId?: number
  status?: WorkOrderStatus | ''
  keyword?: string
}

export interface WorkOrderReleasePayload {
  workshopId?: number | null
  lineId?: number | null
  equipmentId?: number | null
}

export interface ProcessLogPayload {
  stageName: string
  outputQty: number
  remark?: string
}

export interface ExceptionCreatePayload {
  equipmentId?: number | null
  severity: ExceptionSeverity
  exceptionType: string
  description: string
  pauseWorkOrder: boolean
}

export interface QcRecordPayload {
  inspectedQty: number
  qualifiedQty: number
  scrapQty: number
  defectReason?: string
}
