import { request } from './http'
import type { PageResult } from '@/types/api'
import type { EquipmentStatus } from '@/types/auth'
import type {
  MdEquipment,
  MdEquipmentPayload,
  MdEquipmentQuery,
  MdProductionLine,
  MdProductionLinePayload,
  MdProductionLineQuery,
  MdWorkshop,
  MdWorkshopPayload,
  MdWorkshopQuery
} from '@/types/master'

export const masterApi = {
  // 3.1 车间管理
  getWorkshops(params: MdWorkshopQuery) {
    return request<PageResult<MdWorkshop>>({
      url: '/system/workshops',
      method: 'GET',
      params
    })
  },
  getWorkshopOptions() {
    return request<MdWorkshop[]>({
      url: '/system/workshops/options',
      method: 'GET'
    })
  },
  createWorkshop(data: MdWorkshopPayload) {
    return request<number>({
      url: '/system/workshops',
      method: 'POST',
      data
    })
  },
  updateWorkshop(id: number, data: MdWorkshopPayload) {
    return request<null>({
      url: `/system/workshops/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteWorkshop(id: number) {
    return request<null>({
      url: `/system/workshops/${id}`,
      method: 'DELETE'
    })
  },

  // 3.2 生产线管理
  getProductionLines(params: MdProductionLineQuery) {
    return request<PageResult<MdProductionLine>>({
      url: '/system/production-lines',
      method: 'GET',
      params
    })
  },
  getProductionLineOptions(workshopId?: number) {
    return request<MdProductionLine[]>({
      url: '/system/production-lines/options',
      method: 'GET',
      params: workshopId ? { workshopId } : undefined
    })
  },
  createProductionLine(data: MdProductionLinePayload) {
    return request<number>({
      url: '/system/production-lines',
      method: 'POST',
      data
    })
  },
  updateProductionLine(id: number, data: MdProductionLinePayload) {
    return request<null>({
      url: `/system/production-lines/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteProductionLine(id: number) {
    return request<null>({
      url: `/system/production-lines/${id}`,
      method: 'DELETE'
    })
  },

  // 3.3 设备档案管理
  getEquipments(params: MdEquipmentQuery) {
    return request<PageResult<MdEquipment>>({
      url: '/system/equipments',
      method: 'GET',
      params
    })
  },
  createEquipment(data: MdEquipmentPayload) {
    return request<number>({
      url: '/system/equipments',
      method: 'POST',
      data
    })
  },
  updateEquipment(id: number, data: MdEquipmentPayload) {
    return request<null>({
      url: `/system/equipments/${id}`,
      method: 'PUT',
      data
    })
  },
  updateEquipmentStatus(id: number, status: EquipmentStatus) {
    return request<null>({
      url: `/system/equipments/${id}/status`,
      method: 'PATCH',
      params: { status }
    })
  },
  deleteEquipment(id: number) {
    return request<null>({
      url: `/system/equipments/${id}`,
      method: 'DELETE'
    })
  }
}
