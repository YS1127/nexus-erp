import type { CommonStatus, EquipmentStatus } from './auth'
import type { PageQuery } from './api'

export interface MdWorkshop {
  id: number
  tenantId: number
  workshopCode: string
  workshopName: string
  managerId?: number | null
  status: CommonStatus
  createdAt?: string
  updatedAt?: string
}

export interface MdWorkshopPayload {
  id?: number
  workshopCode: string
  workshopName: string
  managerId?: number | null
  status: CommonStatus
}

export interface MdWorkshopQuery extends PageQuery {
  keyword?: string
  status?: CommonStatus | ''
}

export interface MdProductionLine {
  id: number
  tenantId: number
  workshopId: number
  lineCode: string
  lineName: string
  status: CommonStatus
  createdAt?: string
  updatedAt?: string
}

export interface MdProductionLinePayload {
  id?: number
  workshopId: number | undefined
  lineCode: string
  lineName: string
  status: CommonStatus
}

export interface MdProductionLineQuery extends PageQuery {
  workshopId?: number
  keyword?: string
  status?: CommonStatus | ''
}

export interface MdEquipment {
  id: number
  tenantId: number
  workshopId: number
  lineId: number
  deviceCode: string
  deviceName: string
  deviceType?: string
  model?: string
  status: EquipmentStatus
  createdAt?: string
  updatedAt?: string
}

export interface MdEquipmentPayload {
  id?: number
  workshopId: number | undefined
  lineId: number | undefined
  deviceCode: string
  deviceName: string
  deviceType?: string
  model?: string
  status: EquipmentStatus
}

export interface MdEquipmentQuery extends PageQuery {
  workshopId?: number
  lineId?: number
  keyword?: string
  status?: EquipmentStatus | ''
}
