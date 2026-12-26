import { request } from './http'
import type { PageResult } from '@/types/api'
import type {
  PurOrder,
  PurOrderDetailVO,
  PurOrderPayload,
  PurOrderQuery,
  PurReceipt,
  PurReceiptCreatePayload,
  PurReceiptDetailVO,
  PurReceiptQuery,
  PurSupplier,
  PurSupplierPayload,
  PurSupplierQuery,
  SupplierReconciliationVO
} from '@/types/procurement'

export const procurementApi = {
  // 5.1 供应商档案
  getSuppliers(params: PurSupplierQuery) {
    return request<PageResult<PurSupplier>>({
      url: '/procurement/suppliers',
      method: 'GET',
      params
    })
  },
  getSupplierOptions() {
    return request<PurSupplier[]>({
      url: '/procurement/suppliers/options',
      method: 'GET'
    })
  },
  createSupplier(data: PurSupplierPayload) {
    return request<number>({
      url: '/procurement/suppliers',
      method: 'POST',
      data
    })
  },
  updateSupplier(id: number, data: PurSupplierPayload) {
    return request<null>({
      url: `/procurement/suppliers/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteSupplier(id: number) {
    return request<null>({
      url: `/procurement/suppliers/${id}`,
      method: 'DELETE'
    })
  },

  // 5.2 采购订单
  getOrders(params: PurOrderQuery) {
    return request<PageResult<PurOrder>>({
      url: '/procurement/orders',
      method: 'GET',
      params
    })
  },
  getOrderDetail(id: number) {
    return request<PurOrderDetailVO>({
      url: `/procurement/orders/${id}`,
      method: 'GET'
    })
  },
  createOrder(data: PurOrderPayload) {
    return request<number>({
      url: '/procurement/orders',
      method: 'POST',
      data
    })
  },
  updateOrder(id: number, data: PurOrderPayload) {
    return request<null>({
      url: `/procurement/orders/${id}`,
      method: 'PUT',
      data
    })
  },
  submitOrder(id: number) {
    return request<null>({
      url: `/procurement/orders/${id}/submit`,
      method: 'POST'
    })
  },
  approveOrder(id: number) {
    return request<null>({
      url: `/procurement/orders/${id}/approve`,
      method: 'POST'
    })
  },
  rejectOrder(id: number, remark?: string) {
    return request<null>({
      url: `/procurement/orders/${id}/reject`,
      method: 'POST',
      params: remark ? { remark } : undefined
    })
  },
  cancelOrder(id: number) {
    return request<null>({
      url: `/procurement/orders/${id}/cancel`,
      method: 'POST'
    })
  },

  // 5.3 采购入库与供应商对账
  getReceipts(params: PurReceiptQuery) {
    return request<PageResult<PurReceipt>>({
      url: '/procurement/receipts',
      method: 'GET',
      params
    })
  },
  getReceiptDetail(id: number) {
    return request<PurReceiptDetailVO>({
      url: `/procurement/receipts/${id}`,
      method: 'GET'
    })
  },
  createReceipt(data: PurReceiptCreatePayload) {
    return request<number>({
      url: '/procurement/receipts',
      method: 'POST',
      data
    })
  },
  getReconciliation(supplierId?: number) {
    return request<SupplierReconciliationVO[]>({
      url: '/procurement/receipts/reconciliation',
      method: 'GET',
      params: supplierId ? { supplierId } : undefined
    })
  }
}
