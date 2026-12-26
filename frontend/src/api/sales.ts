import { request } from './http'
import type { PageResult } from '@/types/api'
import type {
  SalCustomer,
  SalCustomerPayload,
  SalCustomerQuery,
  SalOrder,
  SalOrderDetailVO,
  SalOrderPayload,
  SalOrderQuery,
  SalReturn,
  SalReturnCreatePayload,
  SalReturnDetailVO,
  SalReturnQuery,
  SalShipment,
  SalShipmentCreatePayload,
  SalShipmentDetailVO,
  SalShipmentQuery
} from '@/types/sales'

export const salesApi = {
  // 7.1 客户档案
  getCustomers(params: SalCustomerQuery) {
    return request<PageResult<SalCustomer>>({
      url: '/sales/customers',
      method: 'GET',
      params
    })
  },
  getCustomerOptions() {
    return request<SalCustomer[]>({
      url: '/sales/customers/options',
      method: 'GET'
    })
  },
  createCustomer(data: SalCustomerPayload) {
    return request<number>({
      url: '/sales/customers',
      method: 'POST',
      data
    })
  },
  updateCustomer(id: number, data: SalCustomerPayload) {
    return request<null>({
      url: `/sales/customers/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteCustomer(id: number) {
    return request<null>({
      url: `/sales/customers/${id}`,
      method: 'DELETE'
    })
  },

  // 7.2 销售订单
  getOrders(params: SalOrderQuery) {
    return request<PageResult<SalOrder>>({
      url: '/sales/orders',
      method: 'GET',
      params
    })
  },
  getOrderDetail(id: number) {
    return request<SalOrderDetailVO>({
      url: `/sales/orders/${id}`,
      method: 'GET'
    })
  },
  createOrder(data: SalOrderPayload) {
    return request<number>({
      url: '/sales/orders',
      method: 'POST',
      data
    })
  },
  updateOrder(id: number, data: SalOrderPayload) {
    return request<null>({
      url: `/sales/orders/${id}`,
      method: 'PUT',
      data
    })
  },
  submitOrder(id: number) {
    return request<null>({
      url: `/sales/orders/${id}/submit`,
      method: 'POST'
    })
  },
  approveOrder(id: number) {
    return request<null>({
      url: `/sales/orders/${id}/approve`,
      method: 'POST'
    })
  },
  rejectOrder(id: number, remark?: string) {
    return request<null>({
      url: `/sales/orders/${id}/reject`,
      method: 'POST',
      params: remark ? { remark } : undefined
    })
  },
  cancelOrder(id: number) {
    return request<null>({
      url: `/sales/orders/${id}/cancel`,
      method: 'POST'
    })
  },

  // 7.3 销售分批发货与签收
  getShipments(params: SalShipmentQuery) {
    return request<PageResult<SalShipment>>({
      url: '/sales/shipments',
      method: 'GET',
      params
    })
  },
  getShipmentDetail(id: number) {
    return request<SalShipmentDetailVO>({
      url: `/sales/shipments/${id}`,
      method: 'GET'
    })
  },
  createShipment(data: SalShipmentCreatePayload) {
    return request<number>({
      url: '/sales/shipments',
      method: 'POST',
      data
    })
  },
  signShipment(id: number) {
    return request<null>({
      url: `/sales/shipments/${id}/sign`,
      method: 'POST'
    })
  },

  // 7.4 销售退货
  getReturns(params: SalReturnQuery) {
    return request<PageResult<SalReturn>>({
      url: '/sales/returns',
      method: 'GET',
      params
    })
  },
  getReturnDetail(id: number) {
    return request<SalReturnDetailVO>({
      url: `/sales/returns/${id}`,
      method: 'GET'
    })
  },
  createReturn(data: SalReturnCreatePayload) {
    return request<number>({
      url: '/sales/returns',
      method: 'POST',
      data
    })
  },
  submitReturn(id: number) {
    return request<null>({
      url: `/sales/returns/${id}/submit`,
      method: 'POST'
    })
  },
  approveReturn(id: number) {
    return request<null>({
      url: `/sales/returns/${id}/approve`,
      method: 'POST'
    })
  },
  rejectReturn(id: number, reason?: string) {
    return request<null>({
      url: `/sales/returns/${id}/reject`,
      method: 'POST',
      params: reason ? { reason } : undefined
    })
  }
}
