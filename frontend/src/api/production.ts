import { request } from './http'
import type { PageResult } from '@/types/api'
import type {
  BomTreeNodeVO,
  ExceptionCreatePayload,
  MrpResultVO,
  ProcessLogPayload,
  ProdBom,
  ProdBomDetailVO,
  ProdBomPayload,
  ProdBomQuery,
  ProdPlan,
  ProdPlanCreatePayload,
  ProdPlanDetailVO,
  ProdPlanQuery,
  ProdWorkOrder,
  QcRecordPayload,
  WorkOrderDetailVO,
  WorkOrderQuery,
  WorkOrderReleasePayload
} from '@/types/production'

export const productionApi = {
  // 6.1 多层级 BOM 管理
  getBoms(params: ProdBomQuery) {
    return request<PageResult<ProdBom>>({
      url: '/production/boms',
      method: 'GET',
      params
    })
  },
  getBomDetail(id: number) {
    return request<ProdBomDetailVO>({
      url: `/production/boms/${id}`,
      method: 'GET'
    })
  },
  getBomTree(productItemId: number) {
    return request<BomTreeNodeVO>({
      url: `/production/boms/tree/${productItemId}`,
      method: 'GET'
    })
  },
  createBom(data: ProdBomPayload) {
    return request<number>({
      url: '/production/boms',
      method: 'POST',
      data
    })
  },
  updateBom(id: number, data: ProdBomPayload) {
    return request<null>({
      url: `/production/boms/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteBom(id: number) {
    return request<null>({
      url: `/production/boms/${id}`,
      method: 'DELETE'
    })
  },

  // 6.2 生产计划与 MRP 展开
  getPlans(params: ProdPlanQuery) {
    return request<PageResult<ProdPlan>>({
      url: '/production/plans',
      method: 'GET',
      params
    })
  },
  getPlanDetail(id: number) {
    return request<ProdPlanDetailVO>({
      url: `/production/plans/${id}`,
      method: 'GET'
    })
  },
  createPlan(data: ProdPlanCreatePayload) {
    return request<number>({
      url: '/production/plans',
      method: 'POST',
      data
    })
  },
  submitPlan(id: number) {
    return request<null>({
      url: `/production/plans/${id}/submit`,
      method: 'POST'
    })
  },
  approvePlan(id: number) {
    return request<null>({
      url: `/production/plans/${id}/approve`,
      method: 'POST'
    })
  },
  rejectPlan(id: number, remark?: string) {
    return request<null>({
      url: `/production/plans/${id}/reject`,
      method: 'POST',
      params: remark ? { remark } : undefined
    })
  },
  releasePlan(id: number) {
    return request<MrpResultVO>({
      url: `/production/plans/${id}/release`,
      method: 'POST'
    })
  },
  cancelPlan(id: number) {
    return request<null>({
      url: `/production/plans/${id}/cancel`,
      method: 'POST'
    })
  },

  // 6.3 生产工单执行、异常与质检入库
  getWorkOrders(params: WorkOrderQuery) {
    return request<PageResult<ProdWorkOrder>>({
      url: '/production/work-orders',
      method: 'GET',
      params
    })
  },
  getWorkOrderDetail(id: number) {
    return request<WorkOrderDetailVO>({
      url: `/production/work-orders/${id}`,
      method: 'GET'
    })
  },
  releaseWorkOrder(id: number, data?: WorkOrderReleasePayload) {
    return request<null>({
      url: `/production/work-orders/${id}/release`,
      method: 'POST',
      data: data || {}
    })
  },
  startWorkOrder(id: number) {
    return request<null>({
      url: `/production/work-orders/${id}/start`,
      method: 'POST'
    })
  },
  addProcessLog(id: number, data: ProcessLogPayload) {
    return request<number>({
      url: `/production/work-orders/${id}/process-logs`,
      method: 'POST',
      data
    })
  },
  reportException(id: number, data: ExceptionCreatePayload) {
    return request<number>({
      url: `/production/work-orders/${id}/exceptions`,
      method: 'POST',
      data
    })
  },
  resolveException(id: number, exceptionId: number, resolutionNote?: string) {
    return request<null>({
      url: `/production/work-orders/${id}/exceptions/${exceptionId}/resolve`,
      method: 'POST',
      params: resolutionNote ? { resolutionNote } : undefined
    })
  },
  completeWorkOrder(id: number) {
    return request<null>({
      url: `/production/work-orders/${id}/complete`,
      method: 'POST'
    })
  },
  submitQc(id: number, data: QcRecordPayload) {
    return request<null>({
      url: `/production/work-orders/${id}/qc`,
      method: 'POST',
      data
    })
  },
  cancelWorkOrder(id: number) {
    return request<null>({
      url: `/production/work-orders/${id}/cancel`,
      method: 'POST'
    })
  }
}
