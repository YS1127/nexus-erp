import type { PageQuery } from './api'

export type FinanceBillStatus = 'UNPAID' | 'PARTIAL_PAID' | 'PAID' | 'CANCELLED'

export type PaymentMethod = 'BANK_TRANSFER' | 'ALIPAY' | 'WECHAT' | 'CASH'

export type PaymentDirection = 'RECEIPT' | 'PAYMENT'

export type ReportGranularity = 'DAY' | 'WEEK' | 'MONTH' | 'QUARTER' | 'YEAR'

export interface FinReceivable {
  id: number
  arNo: string
  customerId: number
  soId: number
  shipmentId: number
  totalAmount: number
  receivedAmount: number
  unpaidAmount: number
  dueDate?: string | null
  lastPaidAt?: string | null
  status: FinanceBillStatus
  createdAt?: string
}

export interface FinReceivableQuery extends PageQuery {
  customerId?: number
  soId?: number
  status?: FinanceBillStatus | ''
  overdueOnly?: boolean
  keyword?: string
}

export interface FinPayable {
  id: number
  apNo: string
  supplierId: number
  poId: number
  receiptId: number
  totalAmount: number
  paidAmount: number
  unpaidAmount: number
  dueDate?: string | null
  lastPaidAt?: string | null
  status: FinanceBillStatus
  createdAt?: string
}

export interface FinPayableQuery extends PageQuery {
  supplierId?: number
  poId?: number
  status?: FinanceBillStatus | ''
  overdueOnly?: boolean
  keyword?: string
}

export interface FinPaymentRecord {
  id: number
  paymentNo: string
  direction: PaymentDirection
  refType: 'AR' | 'AP'
  refId: number
  counterpartyId: number
  amount: number
  paymentMethod: PaymentMethod
  paidAt: string
  remark?: string
  createdAt?: string
}

export interface FinPaymentQuery extends PageQuery {
  direction?: PaymentDirection | ''
  refType?: 'AR' | 'AP' | ''
  refId?: number
}

export interface PaymentSettlePayload {
  refId: number
  amount: number
  paymentMethod: PaymentMethod
  paidAt?: string | null
  remark?: string
}

// 8.2 经营分析报表
export interface ReportDateRange {
  startDate?: string
  endDate?: string
}

export interface ReportOverviewVO {
  procurementCost: number
  productionStandardCost: number
  productionActualMaterialCost: number
  salesRevenue: number
  salesReturnAmount: number
  netSalesRevenue: number
  salesCost: number
  grossProfit: number
  grossMarginPct: number
  arTotalUnpaid: number
  apTotalUnpaid: number
  avgCollectionDays: number
}

export interface ReportTrendPointVO {
  period: string
  procurementCost: number
  salesRevenue: number
  grossProfit: number
}

export interface ProductRankingVO {
  itemId: number
  itemCode: string
  itemName: string
  shippedQty: number
  salesRevenue: number
  salesCost: number
  grossProfit: number
  grossMarginPct: number
}

export interface RegionDistributionVO {
  region: string
  orderCount: number
  salesRevenue: number
  grossProfit: number
}

export interface ReceivableAgingVO {
  avgCollectionDays: number
  totalUnpaid: number
  notOverdueAmount: number
  overdue0To30Days: number
  overdue31To60Days: number
  overdueOver60Days: number
}
