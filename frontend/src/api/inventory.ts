import { request } from './http'
import type { PageResult } from '@/types/api'
import type {
  InvItem,
  InvItemPayload,
  InvItemQuery,
  InvStocktake,
  InvStockTxn,
  ItemType,
  StockAdjustPayload,
  StockBalanceQuery,
  StockBalanceVO,
  StocktakeCreatePayload,
  StocktakeDetailVO,
  StocktakeQuery,
  StockTxnQuery
} from '@/types/inventory'

export const inventoryApi = {
  // 4.1 物料 / SKU 主数据
  getItems(params: InvItemQuery) {
    return request<PageResult<InvItem>>({
      url: '/inventory/items',
      method: 'GET',
      params
    })
  },
  getItemOptions(itemType?: ItemType) {
    return request<InvItem[]>({
      url: '/inventory/items/options',
      method: 'GET',
      params: itemType ? { itemType } : undefined
    })
  },
  getItemById(id: number) {
    return request<InvItem>({
      url: `/inventory/items/${id}`,
      method: 'GET'
    })
  },
  createItem(data: InvItemPayload) {
    return request<number>({
      url: '/inventory/items',
      method: 'POST',
      data
    })
  },
  updateItem(id: number, data: InvItemPayload) {
    return request<null>({
      url: `/inventory/items/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteItem(id: number) {
    return request<null>({
      url: `/inventory/items/${id}`,
      method: 'DELETE'
    })
  },

  // 4.2 库存总览、预警、流水与手工调整
  getStockBalances(params: StockBalanceQuery) {
    return request<PageResult<StockBalanceVO>>({
      url: '/inventory/stocks',
      method: 'GET',
      params
    })
  },
  getStockAlerts(params?: { itemType?: ItemType | ''; keyword?: string }) {
    return request<StockBalanceVO[]>({
      url: '/inventory/stocks/alerts',
      method: 'GET',
      params
    })
  },
  getStockTxns(params: StockTxnQuery) {
    return request<PageResult<InvStockTxn>>({
      url: '/inventory/stocks/txns',
      method: 'GET',
      params
    })
  },
  manualInbound(data: StockAdjustPayload) {
    return request<null>({
      url: '/inventory/stocks/inbound',
      method: 'POST',
      data
    })
  },
  manualOutbound(data: StockAdjustPayload) {
    return request<null>({
      url: '/inventory/stocks/outbound',
      method: 'POST',
      data
    })
  },

  // 4.3 库存盘点单
  getStocktakes(params: StocktakeQuery) {
    return request<PageResult<InvStocktake>>({
      url: '/inventory/stocktakes',
      method: 'GET',
      params
    })
  },
  getStocktakeDetail(id: number) {
    return request<StocktakeDetailVO>({
      url: `/inventory/stocktakes/${id}`,
      method: 'GET'
    })
  },
  createStocktake(data: StocktakeCreatePayload) {
    return request<number>({
      url: '/inventory/stocktakes',
      method: 'POST',
      data
    })
  },
  submitStocktake(id: number) {
    return request<null>({
      url: `/inventory/stocktakes/${id}/submit`,
      method: 'POST'
    })
  },
  approveStocktake(id: number) {
    return request<null>({
      url: `/inventory/stocktakes/${id}/approve`,
      method: 'POST'
    })
  },
  rejectStocktake(id: number, remark?: string) {
    return request<null>({
      url: `/inventory/stocktakes/${id}/reject`,
      method: 'POST',
      params: remark ? { remark } : undefined
    })
  }
}
