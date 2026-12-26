import type { CommonStatus } from './auth'
import type { PageQuery } from './api'

export type ItemType = 'RAW_MATERIAL' | 'SEMI_FINISHED' | 'FINISHED'

export type StockTxnType =
  | 'PURCHASE_IN'
  | 'PROD_PICK'
  | 'PROD_IN'
  | 'SALES_OUT'
  | 'SALES_RETURN_IN'
  | 'STOCKTAKE_GAIN'
  | 'STOCKTAKE_LOSS'
  | 'MANUAL_IN'
  | 'MANUAL_OUT'

export type StocktakeStatus = 'DRAFT' | 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED'

export interface InvItem {
  id: number
  tenantId: number
  itemCode: string
  itemName: string
  itemType: ItemType
  category?: string
  unit: string
  spec?: string
  standardCost: number
  salePrice?: number
  safetyStock: number
  defaultSupplierId?: number | null
  status: CommonStatus
  createdAt?: string
  updatedAt?: string
}

export interface InvItemPayload {
  id?: number
  itemCode: string
  itemName: string
  itemType: ItemType
  category?: string
  unit: string
  spec?: string
  standardCost: number
  salePrice?: number
  safetyStock: number
  defaultSupplierId?: number | null
  status: CommonStatus
}

export interface InvItemQuery extends PageQuery {
  itemType?: ItemType | ''
  keyword?: string
  status?: CommonStatus | ''
}

export interface StockBalanceVO {
  itemId: number
  itemCode: string
  itemName: string
  itemType: ItemType
  category?: string
  unit: string
  standardCost: number
  safetyStock: number
  totalQty: number
  lockedQty: number
  availableQty: number
  belowSafety: boolean
}

export interface StockBalanceQuery extends PageQuery {
  itemType?: ItemType | ''
  keyword?: string
  onlyBelowSafety?: boolean
}

export interface StockAdjustPayload {
  itemId: number | undefined
  qty: number
  unitCost?: number
  remark?: string
}

export interface InvStockTxn {
  id: number
  txnNo: string
  itemId: number
  txnType: StockTxnType
  qtyDelta: number
  beforeQty: number
  afterQty: number
  unitCostSnapshot?: number
  refType?: string
  refId?: number
  refNo?: string
  remark?: string
  createdBy?: number
  createdAt: string
}

export interface StockTxnQuery extends PageQuery {
  itemId?: number
  txnType?: StockTxnType | ''
  refNo?: string
}

export interface InvStocktake {
  id: number
  tenantId?: number
  stocktakeNo: string
  deptId?: number
  ownerId?: number
  status: StocktakeStatus
  remark?: string
  createdAt: string
  updatedAt?: string
}

export interface InvStocktakeItem {
  id: number
  stocktakeId: number
  itemId: number
  bookQty: number
  actualQty: number
  diffQty: number
  unitCostSnapshot?: number
  createdAt?: string
}

export interface StocktakeDetailVO {
  stocktake: InvStocktake
  items: InvStocktakeItem[]
}

export interface StocktakeCreatePayload {
  remark?: string
  items: { itemId: number; actualQty: number }[]
}

export interface StocktakeQuery extends PageQuery {
  status?: StocktakeStatus | ''
  keyword?: string
}
