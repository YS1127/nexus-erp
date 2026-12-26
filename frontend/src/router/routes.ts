import type { RouteRecordRaw } from 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    icon?: string
    perm?: string | string[]
    hidden?: boolean
    requiresAuth?: boolean
  }
}

export interface AppRouteMeta {
  title: string
  icon?: string
  perm?: string | string[]
  hidden?: boolean
  requiresAuth?: boolean
}

export const menuRoutes: RouteRecordRaw[] = [
  {
    path: 'dashboard',
    name: 'Dashboard',
    component: () => import('@/views/dashboard/DashboardView.vue'),
    meta: {
      title: '工作台概览',
      icon: 'Odometer',
      requiresAuth: true
    } satisfies AppRouteMeta
  },
  {
    path: 'system',
    name: 'System',
    redirect: '/system/users',
    meta: {
      title: '系统管理',
      icon: 'Setting',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      {
        path: 'tenants',
        name: 'SystemTenants',
        component: () => import('@/views/system/TenantManagementView.vue'),
        meta: {
          title: '租户管理',
          icon: 'School',
          perm: 'system:tenant:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'users',
        name: 'SystemUsers',
        component: () => import('@/views/system/UserManagementView.vue'),
        meta: {
          title: '用户管理',
          icon: 'User',
          perm: 'system:user:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'roles',
        name: 'SystemRoles',
        component: () => import('@/views/system/RoleManagementView.vue'),
        meta: {
          title: '角色与权限',
          icon: 'Key',
          perm: 'system:role:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'depts',
        name: 'SystemDepts',
        component: () => import('@/views/system/DeptManagementView.vue'),
        meta: {
          title: '部门组织',
          icon: 'OfficeBuilding',
          perm: 'system:dept:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'logs',
        name: 'SystemLogs',
        component: () => import('@/views/system/OperationLogView.vue'),
        meta: {
          title: '操作审计日志',
          icon: 'Document',
          perm: 'system:log:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  },
  {
    path: 'master',
    name: 'Master',
    redirect: '/master/workshops',
    meta: {
      title: '工厂主数据',
      icon: 'Cpu',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      {
        path: 'workshops',
        name: 'MasterWorkshops',
        component: () => import('@/views/master/WorkshopManagementView.vue'),
        meta: {
          title: '车间管理',
          icon: 'House',
          perm: 'master:workshop:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'production-lines',
        name: 'MasterProductionLines',
        component: () => import('@/views/master/ProductionLineManagementView.vue'),
        meta: {
          title: '生产线管理',
          icon: 'Operation',
          perm: 'master:line:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'equipments',
        name: 'MasterEquipments',
        component: () => import('@/views/master/EquipmentManagementView.vue'),
        meta: {
          title: '设备档案',
          icon: 'Monitor',
          perm: 'master:equipment:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  },
  {
    path: 'inventory',
    name: 'Inventory',
    redirect: '/inventory/stocks',
    meta: {
      title: '物料与库存',
      icon: 'Box',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      {
        path: 'items',
        name: 'InventoryItems',
        component: () => import('@/views/inventory/ItemManagementView.vue'),
        meta: {
          title: '物料档案',
          icon: 'Goods',
          perm: 'inventory:item:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'stocks',
        name: 'InventoryStocks',
        component: () => import('@/views/inventory/StockOverviewView.vue'),
        meta: {
          title: '库存总览与预警',
          icon: 'Histogram',
          perm: 'inventory:stock:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'txns',
        name: 'InventoryTxns',
        component: () => import('@/views/inventory/StockTxnView.vue'),
        meta: {
          title: '出入库流水',
          icon: 'List',
          perm: 'inventory:stock:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'stocktakes',
        name: 'InventoryStocktakes',
        component: () => import('@/views/inventory/StocktakeManagementView.vue'),
        meta: {
          title: '库存盘点',
          icon: 'Checked',
          perm: 'inventory:stocktake:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  },
  {
    path: 'procurement',
    name: 'Procurement',
    redirect: '/procurement/orders',
    meta: {
      title: '采购管理',
      icon: 'ShoppingCart',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      {
        path: 'suppliers',
        name: 'ProcurementSuppliers',
        component: () => import('@/views/procurement/SupplierManagementView.vue'),
        meta: {
          title: '供应商档案',
          icon: 'Shop',
          perm: 'procurement:supplier:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'orders',
        name: 'ProcurementOrders',
        component: () => import('@/views/procurement/PurchaseOrderView.vue'),
        meta: {
          title: '采购订单',
          icon: 'Tickets',
          perm: 'procurement:po:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'receipts',
        name: 'ProcurementReceipts',
        component: () => import('@/views/procurement/PurchaseReceiptView.vue'),
        meta: {
          title: '采购入库与对账',
          icon: 'DocumentChecked',
          perm: 'procurement:receipt:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  },
  {
    path: 'production',
    name: 'Production',
    redirect: '/production/work-orders',
    meta: {
      title: '生产管理',
      icon: 'Tools',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      {
        path: 'boms',
        name: 'ProductionBoms',
        component: () => import('@/views/production/BomManagementView.vue'),
        meta: {
          title: '多层级 BOM',
          icon: 'Share',
          perm: 'production:bom:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'plans',
        name: 'ProductionPlans',
        component: () => import('@/views/production/ProductionPlanView.vue'),
        meta: {
          title: '生产计划与 MRP',
          icon: 'Calendar',
          perm: 'production:plan:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'work-orders',
        name: 'ProductionWorkOrders',
        component: () => import('@/views/production/WorkOrderView.vue'),
        meta: {
          title: '生产工单与质检',
          icon: 'Finished',
          perm: 'production:wo:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  },
  {
    path: 'sales',
    name: 'Sales',
    redirect: '/sales/orders',
    meta: {
      title: '销售管理',
      icon: 'Sell',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      {
        path: 'customers',
        name: 'SalesCustomers',
        component: () => import('@/views/sales/CustomerManagementView.vue'),
        meta: {
          title: '客户档案',
          icon: 'UserFilled',
          perm: 'sales:customer:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'orders',
        name: 'SalesOrders',
        component: () => import('@/views/sales/SalesOrderView.vue'),
        meta: {
          title: '销售订单',
          icon: 'Notebook',
          perm: 'sales:order:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'shipments-returns',
        name: 'SalesShipmentsReturns',
        component: () => import('@/views/sales/ShipmentReturnView.vue'),
        meta: {
          title: '发货与退货',
          icon: 'Van',
          perm: ['sales:shipment:view', 'sales:return:view'],
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  },
  {
    path: 'finance',
    name: 'Finance',
    redirect: '/finance/analytics',
    meta: {
      title: '财务与经营分析',
      icon: 'DataAnalysis',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      {
        path: 'analytics',
        name: 'FinanceAnalytics',
        component: () => import('@/views/finance/BusinessAnalyticsView.vue'),
        meta: {
          title: '经营分析看板',
          icon: 'TrendCharts',
          perm: 'finance:report:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'ar-ap',
        name: 'FinanceArAp',
        component: () => import('@/views/finance/ReceivablePayableView.vue'),
        meta: {
          title: '应收与应付账款',
          icon: 'Wallet',
          perm: ['finance:ar:view', 'finance:ap:view'],
          requiresAuth: true
        } satisfies AppRouteMeta
      },
      {
        path: 'payments',
        name: 'FinancePayments',
        component: () => import('@/views/finance/PaymentRecordView.vue'),
        meta: {
          title: '收付款核销流水',
          icon: 'Money',
          perm: 'finance:payment:view',
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  }
]
