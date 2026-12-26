import type { DataScope } from '@/types/auth'
import type { MdEquipment, MdProductionLine, MdWorkshop } from '@/types/master'
import type {
  SysDept,
  SysOperationLog,
  SysPermission,
  SysRole,
  SysTenant,
  SysUser
} from '@/types/system'

export interface MockUserRecord extends SysUser {
  password: string
}

export interface MockRoleRecord extends SysRole {
  permissionIds: number[]
}

export function createInitialTenants(): SysTenant[] {
  return [
    {
      id: 1001,
      tenantCode: 'DEMO',
      tenantName: 'Nexus 演示企业',
      status: 'ACTIVE',
      expiredAt: '2027-12-31T23:59:59',
      createdAt: '2026-12-01 09:00:00'
    }
  ]
}

export const MOCK_PERMISSIONS: SysPermission[] = [
  { id: 1001, permCode: 'system:tenant:view', permName: '租户查看', module: 'system', type: 'MENU' },
  { id: 1002, permCode: 'system:tenant:create', permName: '新增租户', module: 'system', type: 'BUTTON' },
  { id: 1003, permCode: 'system:tenant:update', permName: '编辑租户', module: 'system', type: 'BUTTON' },
  { id: 1004, permCode: 'system:tenant:delete', permName: '删除租户', module: 'system', type: 'BUTTON' },
  { id: 1011, permCode: 'system:dept:view', permName: '部门查看', module: 'system', type: 'MENU' },
  { id: 1012, permCode: 'system:dept:create', permName: '新增部门', module: 'system', type: 'BUTTON' },
  { id: 1013, permCode: 'system:dept:update', permName: '编辑部门', module: 'system', type: 'BUTTON' },
  { id: 1014, permCode: 'system:dept:delete', permName: '删除部门', module: 'system', type: 'BUTTON' },
  { id: 1021, permCode: 'system:user:view', permName: '用户查看', module: 'system', type: 'MENU' },
  { id: 1022, permCode: 'system:user:create', permName: '新增用户', module: 'system', type: 'BUTTON' },
  { id: 1023, permCode: 'system:user:update', permName: '编辑用户', module: 'system', type: 'BUTTON' },
  { id: 1024, permCode: 'system:user:delete', permName: '删除用户', module: 'system', type: 'BUTTON' },
  { id: 1031, permCode: 'system:role:view', permName: '角色查看', module: 'system', type: 'MENU' },
  { id: 1032, permCode: 'system:role:create', permName: '新增角色', module: 'system', type: 'BUTTON' },
  { id: 1033, permCode: 'system:role:update', permName: '编辑角色', module: 'system', type: 'BUTTON' },
  { id: 1034, permCode: 'system:role:delete', permName: '删除角色', module: 'system', type: 'BUTTON' },
  { id: 1041, permCode: 'system:log:view', permName: '审计日志查看', module: 'system', type: 'MENU' },
  { id: 2001, permCode: 'master:workshop:view', permName: '车间查看', module: 'master', type: 'MENU' },
  { id: 2002, permCode: 'master:workshop:create', permName: '新增车间', module: 'master', type: 'BUTTON' },
  { id: 2003, permCode: 'master:workshop:update', permName: '编辑车间', module: 'master', type: 'BUTTON' },
  { id: 2004, permCode: 'master:workshop:delete', permName: '删除车间', module: 'master', type: 'BUTTON' },
  { id: 2011, permCode: 'master:line:view', permName: '产线查看', module: 'master', type: 'MENU' },
  { id: 2012, permCode: 'master:line:create', permName: '新增产线', module: 'master', type: 'BUTTON' },
  { id: 2013, permCode: 'master:line:update', permName: '编辑产线', module: 'master', type: 'BUTTON' },
  { id: 2014, permCode: 'master:line:delete', permName: '删除产线', module: 'master', type: 'BUTTON' },
  { id: 2021, permCode: 'master:equipment:view', permName: '设备查看', module: 'master', type: 'MENU' },
  { id: 2022, permCode: 'master:equipment:create', permName: '新增设备', module: 'master', type: 'BUTTON' },
  { id: 2023, permCode: 'master:equipment:update', permName: '编辑设备', module: 'master', type: 'BUTTON' },
  { id: 2024, permCode: 'master:equipment:delete', permName: '删除设备', module: 'master', type: 'BUTTON' }
]

export function createInitialDepts(): (SysDept & { tenantId: number })[] {
  return [
    { id: 100101, tenantId: 1001, parentId: 0, ancestors: '0', deptName: 'Nexus 总部', sortOrder: 1, status: 'ACTIVE' },
    { id: 100102, tenantId: 1001, parentId: 100101, ancestors: '0,100101', deptName: '生产制造部', sortOrder: 1, status: 'ACTIVE' },
    { id: 100103, tenantId: 1001, parentId: 100101, ancestors: '0,100101', deptName: '供应链部', sortOrder: 2, status: 'ACTIVE' }
  ]
}

export function createInitialRoles(): MockRoleRecord[] {
  return [
    {
      id: 100101,
      tenantId: 1001,
      roleCode: 'ADMIN',
      roleName: '系统管理员',
      dataScope: 'ALL',
      status: 'ACTIVE',
      permissionIds: MOCK_PERMISSIONS.map((p) => p.id),
      createdAt: '2026-12-01 09:00:00'
    },
    {
      id: 100102,
      tenantId: 1001,
      roleCode: 'PROD_MGR',
      roleName: '生产经理',
      dataScope: 'DEPT_AND_SUB',
      status: 'ACTIVE',
      permissionIds: [1011, 1021, 1041, 2001, 2002, 2003, 2011, 2012, 2013, 2021, 2022, 2023],
      createdAt: '2026-12-01 09:30:00'
    }
  ]
}

export function createInitialUsers(): MockUserRecord[] {
  return [
    {
      id: 100101,
      tenantId: 1001,
      deptId: 100101,
      username: 'admin',
      password: 'Admin@123',
      realName: '系统管理员',
      phone: '13800138000',
      email: 'admin@nexus-erp.local',
      status: 'ACTIVE',
      roleIds: [100101],
      createdAt: '2026-12-01 09:00:00'
    }
  ]
}

export function createInitialLogs(): SysOperationLog[] {
  return [
    {
      id: 500001,
      tenantId: 1001,
      userId: 100101,
      deptId: 100101,
      module: 'auth',
      action: '用户登录',
      method: 'POST /api/v1/auth/login',
      requestParams: '{"tenantCode":"DEMO","username":"admin"}',
      status: 'SUCCESS',
      costMs: 32,
      ip: '127.0.0.1',
      createdAt: '2026-12-26 09:00:00'
    }
  ]
}

export function createInitialWorkshops(): MdWorkshop[] {
  return [
    {
      id: 1000001,
      tenantId: 1001,
      workshopCode: 'WS-01',
      workshopName: '一号总装车间',
      managerId: 100101,
      status: 'ACTIVE',
      createdAt: '2026-12-20 10:00:00'
    }
  ]
}

export function createInitialLines(): MdProductionLine[] {
  return [
    {
      id: 1000002,
      tenantId: 1001,
      workshopId: 1000001,
      lineCode: 'LINE-A',
      lineName: 'A 装配产线',
      status: 'ACTIVE',
      createdAt: '2026-12-20 10:15:00'
    }
  ]
}

export function createInitialEquipments(): MdEquipment[] {
  return [
    {
      id: 1000003,
      tenantId: 1001,
      workshopId: 1000001,
      lineId: 1000002,
      deviceCode: 'EQ-CNC-01',
      deviceName: '数控加工中心 01',
      deviceType: 'CNC',
      model: 'VMC-850',
      status: 'IDLE',
      createdAt: '2026-12-20 10:30:00'
    }
  ]
}

export const DATA_SCOPE_PRIORITY: Record<DataScope, number> = {
  ALL: 4,
  DEPT_AND_SUB: 3,
  DEPT_ONLY: 2,
  SELF: 1
}
