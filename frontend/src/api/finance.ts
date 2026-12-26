import { request } from './http'
import type { PageResult } from '@/types/api'
import type {
  FinPayable,
  FinPayableQuery,
  FinPaymentQuery,
  FinPaymentRecord,
  FinReceivable,
  FinReceivableQuery,
  PaymentSettlePayload,
  ProductRankingVO,
  ReceivableAgingVO,
  RegionDistributionVO,
  ReportDateRange,
  ReportGranularity,
  ReportOverviewVO,
  ReportTrendPointVO
} from '@/types/finance'

export const financeApi = {
  // 8.1 应收、应付、收付款核销
  getReceivables(params: FinReceivableQuery) {
    return request<PageResult<FinReceivable>>({
      url: '/finance/receivables',
      method: 'GET',
      params
    })
  },
  getPayables(params: FinPayableQuery) {
    return request<PageResult<FinPayable>>({
      url: '/finance/payables',
      method: 'GET',
      params
    })
  },
  getPayments(params: FinPaymentQuery) {
    return request<PageResult<FinPaymentRecord>>({
      url: '/finance/payments',
      method: 'GET',
      params
    })
  },
  receivePayment(data: PaymentSettlePayload) {
    return request<number>({
      url: '/finance/payments/receive',
      method: 'POST',
      data
    })
  },
  payPayable(data: PaymentSettlePayload) {
    return request<number>({
      url: '/finance/payments/pay',
      method: 'POST',
      data
    })
  },

  // 8.2 经营分析报表
  getReportOverview(params?: ReportDateRange) {
    return request<ReportOverviewVO>({
      url: '/finance/reports/overview',
      method: 'GET',
      params
    })
  },
  getReportTrends(params: ReportDateRange & { granularity: ReportGranularity }) {
    return request<ReportTrendPointVO[]>({
      url: '/finance/reports/trends',
      method: 'GET',
      params
    })
  },
  getProductRanking(params?: ReportDateRange & { limit?: number }) {
    return request<ProductRankingVO[]>({
      url: '/finance/reports/product-ranking',
      method: 'GET',
      params
    })
  },
  getRegionDistribution(params?: ReportDateRange) {
    return request<RegionDistributionVO[]>({
      url: '/finance/reports/region-distribution',
      method: 'GET',
      params
    })
  },
  getReceivableAging() {
    return request<ReceivableAgingVO>({
      url: '/finance/reports/receivable-aging',
      method: 'GET'
    })
  }
}
