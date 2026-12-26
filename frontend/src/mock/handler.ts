import type { AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import type { ApiResponse, PageResult } from '@/types/api'
import type {
  ChangePasswordPayload,
  DataScope,
  EquipmentStatus,
  LoginPayload,
  LoginResult,
  UserProfile
} from '@/types/auth'
import type {
  MdEquipment,
  MdEquipmentPayload,
  MdProductionLine,
  MdProductionLinePayload,
  MdWorkshop,
  MdWorkshopPayload
} from '@/types/master'
import type {
  SysDept,
  SysDeptPayload,
  SysOperationLog,
  SysRolePayload,
  SysTenant,
  SysTenantPayload,
  SysUser,
  SysUserPayload
} from '@/types/system'
import {
  createInitialDepts,
  createInitialEquipments,
  createInitialLines,
  createInitialLogs,
  createInitialRoles,
  createInitialTenants,
  createInitialUsers,
  createInitialWorkshops,
  DATA_SCOPE_PRIORITY,
  MOCK_PERMISSIONS,
  type MockRoleRecord,
  type MockUserRecord
} from './data'

let tenants: SysTenant[] = createInitialTenants()
let depts = createInitialDepts()
let roles: MockRoleRecord[] = createInitialRoles()
let users: MockUserRecord[] = createInitialUsers()
let logs: SysOperationLog[] = createInitialLogs()
let workshops: MdWorkshop[] = createInitialWorkshops()
let lines: MdProductionLine[] = createInitialLines()
let equipments: MdEquipment[] = createInitialEquipments()
let idSeq = 2000000

const nextId = () => ++idSeq

const nowStr = () => {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

const traceId = () => Math.random().toString(16).slice(2, 18)

function ok<T>(config: InternalAxiosRequestConfig, data: T): AxiosResponse<ApiResponse<T>> {
  return {
    data: { code: 0, message: 'OK', data, traceId: traceId() },
    status: 200,
    statusText: 'OK',
    headers: {},
    config
  }
}

function fail(
  config: InternalAxiosRequestConfig,
  code: number,
  message: string
): AxiosResponse<ApiResponse<null>> {
  return {
    data: { code, message, data: null, traceId: traceId() },
    status: 200,
    statusText: 'OK',
    headers: {},
    config
  }
}

function buildDeptTree(flat: SysDept[]): SysDept[] {
  const sorted = [...flat].sort((a, b) => a.sortOrder - b.sortOrder)
  const map = new Map<number, SysDept>()
  const roots: SysDept[] = []
  sorted.forEach((item) => map.set(item.id, { ...item, children: [] }))
  map.forEach((node) => {
    if (!node.parentId || node.parentId === 0) {
      roots.push(node)
    } else {
      const parent = map.get(node.parentId)
      if (parent) {
        parent.children = parent.children || []
        parent.children.push(node)
      } else {
        roots.push(node)
      }
    }
  })
  return roots
}

function resolveUserProfile(user: MockUserRecord): UserProfile {
  const userRoles = roles.filter(
    (r) => r.tenantId === user.tenantId && user.roleIds.includes(r.id) && r.status === 'ACTIVE'
  )
  const permIdSet = new Set<number>()
  let maxScope: DataScope = 'SELF'
  userRoles.forEach((r) => {
    r.permissionIds.forEach((pid) => permIdSet.add(pid))
    if (DATA_SCOPE_PRIORITY[r.dataScope] > DATA_SCOPE_PRIORITY[maxScope]) {
      maxScope = r.dataScope
    }
  })
  const permissions = MOCK_PERMISSIONS.filter((p) => permIdSet.has(p.id)).map((p) => p.permCode)

  return {
    userId: user.id,
    tenantId: user.tenantId,
    deptId: user.deptId,
    username: user.username,
    realName: user.realName,
    roles: userRoles.map((r) => r.roleCode),
    permissions,
    dataScope: maxScope
  }
}

function parseToken(config: InternalAxiosRequestConfig): MockUserRecord | null {
  const auth = String(config.headers?.Authorization || config.headers?.authorization || '')
  if (!auth.startsWith('Bearer mock-jwt:')) return null
  const [, tenantIdStr, userIdStr] = auth.replace('Bearer ', '').split(':')
  const tenantId = Number(tenantIdStr)
  const userId = Number(userIdStr)
  return users.find((u) => u.tenantId === tenantId && u.id === userId) || null
}

function recordAudit(
  actor: MockUserRecord,
  module: string,
  action: string,
  method: string,
  params: unknown
) {
  logs.unshift({
    id: nextId(),
    tenantId: actor.tenantId,
    userId: actor.id,
    deptId: actor.deptId,
    module,
    action,
    method,
    requestParams: JSON.stringify(params ?? {}),
    status: 'SUCCESS',
    costMs: Math.floor(Math.random() * 40) + 10,
    ip: '127.0.0.1',
    createdAt: nowStr()
  })
}

function paginate<T>(list: T[], pageNum = 1, pageSize = 20): PageResult<T> {
  const p = Math.max(1, Number(pageNum) || 1)
  const s = Math.max(1, Number(pageSize) || 20)
  const start = (p - 1) * s
  return { records: list.slice(start, start + s), total: list.length, pageNum: p, pageSize: s }
}

export async function mockAdapter(
  config: InternalAxiosRequestConfig
): Promise<AxiosResponse<ApiResponse<unknown>>> {
  await new Promise((r) => setTimeout(r, 80))

  const method = (config.method || 'get').toUpperCase()
  const path = (config.url || '').replace(/^\/api\/v1/, '')
  const params = (config.params || {}) as Record<string, string | number | undefined>
  const body = typeof config.data === 'string' ? JSON.parse(config.data || '{}') : config.data || {}

  // 1. Auth
  if (method === 'GET' && path === '/auth/tenants') {
    return ok(
      config,
      tenants
        .filter((t) => t.status === 'ACTIVE')
        .map(({ id, tenantCode, tenantName }) => ({ id, tenantCode, tenantName }))
    )
  }

  if (method === 'POST' && path === '/auth/login') {
    const payload = body as LoginPayload
    const tenant = tenants.find((t) => t.tenantCode === payload.tenantCode && t.status === 'ACTIVE')
    if (!tenant) return fail(config, 40301, '租户不存在或不可用')
    const user = users.find((u) => u.tenantId === tenant.id && u.username === payload.username)
    if (!user || user.password !== payload.password) return fail(config, 40103, '用户名或密码错误')
    if (user.status !== 'ACTIVE') return fail(config, 40300, '账号已停用')
    recordAudit(user, 'auth', '用户登录', 'POST /api/v1/auth/login', {
      tenantCode: payload.tenantCode,
      username: payload.username
    })
    const result: LoginResult = {
      accessToken: `mock-jwt:${tenant.id}:${user.id}`,
      tokenType: 'Bearer',
      expiresIn: 86400,
      user: resolveUserProfile(user)
    }
    return ok(config, result)
  }

  const actor = parseToken(config)
  if (!actor) return fail(config, 40100, '未登录或 Token 已过期')
  const tenantId = actor.tenantId

  if (method === 'GET' && path === '/auth/me') return ok(config, resolveUserProfile(actor))
  if (method === 'POST' && path === '/auth/logout') return ok(config, null)
  if (method === 'PUT' && path === '/auth/change-password') {
    const p = body as ChangePasswordPayload
    if (actor.password !== p.oldPassword) return fail(config, 40001, '原密码不正确')
    actor.password = p.newPassword
    return ok(config, null)
  }

  // 2.1 Tenants
  if (method === 'GET' && path === '/system/tenants') {
    const kw = String(params.keyword || '').toLowerCase()
    const st = String(params.status || '')
    const list = tenants.filter(
      (t) =>
        (!st || t.status === st) &&
        (!kw || t.tenantCode.toLowerCase().includes(kw) || t.tenantName.toLowerCase().includes(kw))
    )
    return ok(config, paginate(list, Number(params.pageNum), Number(params.pageSize)))
  }
  if (method === 'POST' && path === '/system/tenants') {
    const p = body as SysTenantPayload
    const id = nextId()
    tenants.unshift({ id, ...p, createdAt: nowStr() })
    return ok(config, id)
  }
  const tenantMatch = path.match(/^\/system\/tenants\/(\d+)$/)
  if (tenantMatch) {
    const id = Number(tenantMatch[1])
    const idx = tenants.findIndex((t) => t.id === id)
    if (idx === -1) return fail(config, 40004, '租户不存在')
    if (method === 'PUT') {
      tenants[idx] = { ...tenants[idx], ...(body as SysTenantPayload) }
      return ok(config, null)
    }
    if (method === 'DELETE') {
      tenants.splice(idx, 1)
      return ok(config, null)
    }
  }

  // 2.2 Depts
  if (method === 'GET' && path === '/system/depts/tree') {
    return ok(config, buildDeptTree(depts.filter((d) => d.tenantId === tenantId)))
  }
  if (method === 'POST' && path === '/system/depts') {
    const p = body as SysDeptPayload
    const parent = depts.find((d) => d.tenantId === tenantId && d.id === p.parentId)
    const id = nextId()
    depts.push({
      id,
      tenantId,
      parentId: parent ? parent.id : 0,
      ancestors: parent ? `${parent.ancestors},${parent.id}` : '0',
      deptName: p.deptName,
      sortOrder: p.sortOrder,
      status: p.status
    })
    return ok(config, id)
  }
  const deptMatch = path.match(/^\/system\/depts\/(\d+)$/)
  if (deptMatch) {
    const id = Number(deptMatch[1])
    const idx = depts.findIndex((d) => d.tenantId === tenantId && d.id === id)
    if (idx === -1) return fail(config, 40004, '部门不存在')
    if (method === 'PUT') {
      const p = body as SysDeptPayload
      depts[idx] = { ...depts[idx], deptName: p.deptName, sortOrder: p.sortOrder, status: p.status }
      return ok(config, null)
    }
    if (method === 'DELETE') {
      if (depts.some((d) => d.tenantId === tenantId && d.parentId === id)) {
        return fail(config, 40900, '存在下级部门，无法删除')
      }
      depts.splice(idx, 1)
      return ok(config, null)
    }
  }

  // 2.3 Users
  if (method === 'GET' && path === '/system/users') {
    const kw = String(params.keyword || '').toLowerCase()
    const deptId = params.deptId ? Number(params.deptId) : undefined
    const list: SysUser[] = users
      .filter(
        (u) =>
          u.tenantId === tenantId &&
          (!deptId || u.deptId === deptId) &&
          (!kw || u.username.toLowerCase().includes(kw) || u.realName.toLowerCase().includes(kw))
      )
      .map(({ password: _p, ...rest }) => rest)
    return ok(config, paginate(list, Number(params.pageNum), Number(params.pageSize)))
  }
  if (method === 'POST' && path === '/system/users') {
    const p = body as SysUserPayload
    const id = nextId()
    users.unshift({
      id,
      tenantId,
      deptId: Number(p.deptId),
      username: p.username,
      password: p.password || 'Password@123',
      realName: p.realName,
      phone: p.phone,
      email: p.email,
      status: p.status,
      roleIds: p.roleIds,
      createdAt: nowStr()
    })
    return ok(config, id)
  }
  const resetPwdMatch = path.match(/^\/system\/users\/(\d+)\/reset-password$/)
  if (method === 'PUT' && resetPwdMatch) {
    const id = Number(resetPwdMatch[1])
    const u = users.find((x) => x.tenantId === tenantId && x.id === id)
    if (!u) return fail(config, 40004, '用户不存在')
    u.password = String((body as { newPassword: string }).newPassword || 'Password@123')
    return ok(config, null)
  }
  const userMatch = path.match(/^\/system\/users\/(\d+)$/)
  if (userMatch) {
    const id = Number(userMatch[1])
    const idx = users.findIndex((u) => u.tenantId === tenantId && u.id === id)
    if (idx === -1) return fail(config, 40004, '用户不存在')
    if (method === 'PUT') {
      const p = body as SysUserPayload
      users[idx] = {
        ...users[idx],
        deptId: Number(p.deptId),
        realName: p.realName,
        phone: p.phone,
        email: p.email,
        status: p.status,
        roleIds: p.roleIds,
        ...(p.password ? { password: p.password } : {})
      }
      return ok(config, null)
    }
    if (method === 'DELETE') {
      users.splice(idx, 1)
      return ok(config, null)
    }
  }

  // 2.4 Roles & Permissions
  if (method === 'GET' && path === '/system/permissions') return ok(config, MOCK_PERMISSIONS)
  if (method === 'GET' && path === '/system/roles') {
    return ok(
      config,
      roles
        .filter((r) => r.tenantId === tenantId)
        .map(({ permissionIds: _pids, ...rest }) => rest)
    )
  }
  const rolePermMatch = path.match(/^\/system\/roles\/(\d+)\/permissions$/)
  if (rolePermMatch) {
    const id = Number(rolePermMatch[1])
    const r = roles.find((x) => x.tenantId === tenantId && x.id === id)
    if (!r) return fail(config, 40004, '角色不存在')
    if (method === 'GET') return ok(config, r.permissionIds)
    if (method === 'PUT') {
      r.permissionIds = Array.isArray(body) ? body : []
      return ok(config, null)
    }
  }
  if (method === 'POST' && path === '/system/roles') {
    const p = body as SysRolePayload
    const id = nextId()
    roles.unshift({ id, tenantId, ...p, createdAt: nowStr() })
    return ok(config, id)
  }
  const roleMatch = path.match(/^\/system\/roles\/(\d+)$/)
  if (roleMatch) {
    const id = Number(roleMatch[1])
    const idx = roles.findIndex((r) => r.tenantId === tenantId && r.id === id)
    if (idx === -1) return fail(config, 40004, '角色不存在')
    if (method === 'PUT') {
      roles[idx] = { ...roles[idx], ...(body as SysRolePayload) }
      return ok(config, null)
    }
    if (method === 'DELETE') {
      roles.splice(idx, 1)
      return ok(config, null)
    }
  }

  // 2.5 Operation Logs
  if (method === 'GET' && path === '/system/operation-logs') {
    const mod = String(params.module || '')
    const st = String(params.status || '')
    const list = logs.filter(
      (l) => l.tenantId === tenantId && (!mod || l.module === mod) && (!st || l.status === st)
    )
    return ok(config, paginate(list, Number(params.pageNum), Number(params.pageSize)))
  }

  // 3.1 Workshops
  if (method === 'GET' && path === '/system/workshops/options') {
    return ok(config, workshops.filter((w) => w.tenantId === tenantId && w.status === 'ACTIVE'))
  }
  if (method === 'GET' && path === '/system/workshops') {
    const kw = String(params.keyword || '').toLowerCase()
    const st = String(params.status || '')
    const list = workshops.filter(
      (w) =>
        w.tenantId === tenantId &&
        (!st || w.status === st) &&
        (!kw || w.workshopCode.toLowerCase().includes(kw) || w.workshopName.toLowerCase().includes(kw))
    )
    return ok(config, paginate(list, Number(params.pageNum), Number(params.pageSize)))
  }
  if (method === 'POST' && path === '/system/workshops') {
    const id = nextId()
    workshops.unshift({ id, tenantId, ...(body as MdWorkshopPayload), createdAt: nowStr() })
    return ok(config, id)
  }
  const wsMatch = path.match(/^\/system\/workshops\/(\d+)$/)
  if (wsMatch) {
    const id = Number(wsMatch[1])
    const idx = workshops.findIndex((w) => w.tenantId === tenantId && w.id === id)
    if (idx === -1) return fail(config, 40004, '车间不存在')
    if (method === 'PUT') {
      workshops[idx] = { ...workshops[idx], ...(body as MdWorkshopPayload) }
      return ok(config, null)
    }
    if (method === 'DELETE') {
      if (lines.some((l) => l.tenantId === tenantId && l.workshopId === id)) {
        return fail(config, 40900, '车间下存在关联产线，无法删除')
      }
      workshops.splice(idx, 1)
      return ok(config, null)
    }
  }

  // 3.2 Production Lines
  if (method === 'GET' && path === '/system/production-lines/options') {
    const wsId = params.workshopId ? Number(params.workshopId) : undefined
    return ok(
      config,
      lines.filter(
        (l) => l.tenantId === tenantId && l.status === 'ACTIVE' && (!wsId || l.workshopId === wsId)
      )
    )
  }
  if (method === 'GET' && path === '/system/production-lines') {
    const wsId = params.workshopId ? Number(params.workshopId) : undefined
    const kw = String(params.keyword || '').toLowerCase()
    const st = String(params.status || '')
    const list = lines.filter(
      (l) =>
        l.tenantId === tenantId &&
        (!wsId || l.workshopId === wsId) &&
        (!st || l.status === st) &&
        (!kw || l.lineCode.toLowerCase().includes(kw) || l.lineName.toLowerCase().includes(kw))
    )
    return ok(config, paginate(list, Number(params.pageNum), Number(params.pageSize)))
  }
  if (method === 'POST' && path === '/system/production-lines') {
    const p = body as MdProductionLinePayload
    const id = nextId()
    lines.unshift({ id, tenantId, ...p, workshopId: Number(p.workshopId), createdAt: nowStr() })
    return ok(config, id)
  }
  const lineMatch = path.match(/^\/system\/production-lines\/(\d+)$/)
  if (lineMatch) {
    const id = Number(lineMatch[1])
    const idx = lines.findIndex((l) => l.tenantId === tenantId && l.id === id)
    if (idx === -1) return fail(config, 40004, '产线不存在')
    if (method === 'PUT') {
      const p = body as MdProductionLinePayload
      lines[idx] = { ...lines[idx], ...p, workshopId: Number(p.workshopId) }
      return ok(config, null)
    }
    if (method === 'DELETE') {
      if (equipments.some((e) => e.tenantId === tenantId && e.lineId === id)) {
        return fail(config, 40900, '产线下存在关联设备，无法删除')
      }
      lines.splice(idx, 1)
      return ok(config, null)
    }
  }

  // 3.3 Equipments
  if (method === 'GET' && path === '/system/equipments') {
    const wsId = params.workshopId ? Number(params.workshopId) : undefined
    const lineId = params.lineId ? Number(params.lineId) : undefined
    const kw = String(params.keyword || '').toLowerCase()
    const st = String(params.status || '')
    const list = equipments.filter(
      (e) =>
        e.tenantId === tenantId &&
        (!wsId || e.workshopId === wsId) &&
        (!lineId || e.lineId === lineId) &&
        (!st || e.status === st) &&
        (!kw || e.deviceCode.toLowerCase().includes(kw) || e.deviceName.toLowerCase().includes(kw))
    )
    return ok(config, paginate(list, Number(params.pageNum), Number(params.pageSize)))
  }
  if (method === 'POST' && path === '/system/equipments') {
    const p = body as MdEquipmentPayload
    const id = nextId()
    equipments.unshift({
      id,
      tenantId,
      ...p,
      workshopId: Number(p.workshopId),
      lineId: Number(p.lineId),
      createdAt: nowStr()
    })
    return ok(config, id)
  }
  const eqStatusMatch = path.match(/^\/system\/equipments\/(\d+)\/status$/)
  if (method === 'PATCH' && eqStatusMatch) {
    const id = Number(eqStatusMatch[1])
    const eq = equipments.find((e) => e.tenantId === tenantId && e.id === id)
    if (!eq) return fail(config, 40004, '设备不存在')
    eq.status = String(params.status) as EquipmentStatus
    return ok(config, null)
  }
  const eqMatch = path.match(/^\/system\/equipments\/(\d+)$/)
  if (eqMatch) {
    const id = Number(eqMatch[1])
    const idx = equipments.findIndex((e) => e.tenantId === tenantId && e.id === id)
    if (idx === -1) return fail(config, 40004, '设备不存在')
    if (method === 'PUT') {
      const p = body as MdEquipmentPayload
      equipments[idx] = {
        ...equipments[idx],
        ...p,
        workshopId: Number(p.workshopId),
        lineId: Number(p.lineId)
      }
      return ok(config, null)
    }
    if (method === 'DELETE') {
      equipments.splice(idx, 1)
      return ok(config, null)
    }
  }

  return fail(config, 40004, `Mock 接口未定义: ${method} ${path}`)
}
