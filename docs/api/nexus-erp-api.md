# Nexus ERP 后端 API 接口文档

> **用途**：供前端开发与前端 Agent 直接对接使用，每完成一个后端功能块即同步更新本文档。  
> **Base URL**：`http://localhost:8080`  
> **Swagger UI**：`http://localhost:8080/swagger-ui.html`  
> **OpenAPI JSON**：`http://localhost:8080/v3/api-docs`

---

## 0. 全局约定

### 0.1 认证方式
- 除白名单接口（`GET /api/v1/auth/tenants`、`POST /api/v1/auth/login`）外，所有接口均需在请求头携带 JWT：
  ```http
  Authorization: Bearer <accessToken>
  ```
- 默认演示账号（种子数据）：
  - `tenantCode`: `DEMO`
  - `username`: `admin`
  - `password`: `Admin@123`

### 0.2 统一响应体 `R<T>`
```json
{
  "code": 0,
  "message": "OK",
  "data": {},
  "traceId": "a1b2c3d4e5f60708"
}
```

### 0.3 统一分页结构 `PageResult<T>`
分页查询通用 Query 参数：`pageNum`（默认 `1`，最小 `1`）、`pageSize`（默认 `20`，范围 `1..200`）。
```json
{
  "records": [],
  "total": 100,
  "pageNum": 1,
  "pageSize": 20
}
```

### 0.4 业务错误码
| `code` | HTTP 状态 | 含义 |
| :--- | :--- | :--- |
| `0` | 200 | 成功 |
| `40000` / `40001` | 400 | 请求参数错误 / 字段校验失败 |
| `40002` | 400 | 非法单据状态流转 |
| `40003` | 400 | BOM 环路检测失败 |
| `40004` | 404 | 资源不存在 |
| `40100` / `40101` / `40102` / `40103` | 401 | 未登录 / Token 过期 / Token 无效 / 用户名或密码错误 |
| `40300` / `40301` / `40302` | 403 | 无权限 / 租户不可用 / 数据权限不足 |
| `40900` / `40901` / `40902` / `40903` | 409 | 资源冲突（如存在下级引用）/ 库存不足 / 并发乐观锁冲突 / 编码重复 |
| `50000` / `50001` | 500 | 系统内部错误 / 分布式锁获取失败 |

---

## 1. 认证与账号（`/api/v1/auth`）

### 1.1 获取可选租户列表（登录页下拉）
- **接口**：`GET /api/v1/auth/tenants`
- **鉴权**：无需登录
- **响应 `data`**：`TenantOptionVO[]`
  ```json
  [
    { "id": 1001, "tenantCode": "DEMO", "tenantName": "Nexus 演示企业" }
  ]
  ```

### 1.2 用户登录
- **接口**：`POST /api/v1/auth/login`
- **鉴权**：无需登录
- **请求体**：
  ```json
  {
    "tenantCode": "DEMO",
    "username": "admin",
    "password": "Admin@123"
  }
  ```
- **响应 `data`**：`LoginResponse`
  ```json
  {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "expiresIn": 86400,
    "user": {
      "userId": 100101,
      "tenantId": 1001,
      "deptId": 100101,
      "username": "admin",
      "realName": "系统管理员",
      "roles": ["ADMIN"],
      "permissions": [],
      "dataScope": "ALL"
    }
  }
  ```
  > 注：`ADMIN` 角色在后端具备全量权限；前端动态菜单/按钮权限可结合 `roles.includes('ADMIN') || permissions.includes(code)` 判断。

### 1.3 获取当前登录用户信息
- **接口**：`GET /api/v1/auth/me`
- **鉴权**：需登录
- **响应 `data`**：同上 `user` 对象（`LoginUser`）。

### 1.4 当前用户修改密码
- **接口**：`PUT /api/v1/auth/change-password`
- **鉴权**：需登录
- **请求体**：
  ```json
  {
    "oldPassword": "Admin@123",
    "newPassword": "NewPassword@123"
  }
  ```
  - `newPassword` 长度：`6..64`
- **响应 `data`**：`null`

### 1.5 退出登录
- **接口**：`POST /api/v1/auth/logout`
- **鉴权**：需登录（前端清除本地 Token）
- **响应 `data`**：`null`

---

## 2. 系统管理（`/api/v1/system`）

### 2.1 租户管理（`/api/v1/system/tenants`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/system/tenants` | `system:tenant:view` | 分页查询（Query: `pageNum`, `pageSize`, `keyword`, `status`） |
| `POST` | `/api/v1/system/tenants` | `system:tenant:create` | 新增租户，返回新建 `id` |
| `PUT` | `/api/v1/system/tenants/{id}` | `system:tenant:update` | 更新租户名称、状态、有效期 |
| `DELETE` | `/api/v1/system/tenants/{id}` | `system:tenant:delete` | 逻辑删除租户 |

- **请求体（POST / PUT）**：
  ```json
  {
    "tenantCode": "ACME",
    "tenantName": "ACME 制造",
    "status": "ACTIVE",
    "expiredAt": "2027-12-31T23:59:59"
  }
  ```
  - `status`：`ACTIVE` / `SUSPENDED`；`expiredAt` 可选。
- **实体字段（`SysTenant`）**：`id`, `tenantCode`, `tenantName`, `status`, `expiredAt`, `createdAt`, `updatedAt`。

### 2.2 部门管理（`/api/v1/system/depts`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/system/depts/tree` | `system:dept:view` | 获取当前租户完整部门树（`DeptTreeVO[]`） |
| `POST` | `/api/v1/system/depts` | `system:dept:create` | 新增部门（自动计算 `ancestors`），返回 `id` |
| `PUT` | `/api/v1/system/depts/{id}` | `system:dept:update` | 更新部门名称、排序、状态 |
| `DELETE` | `/api/v1/system/depts/{id}` | `system:dept:delete` | 删除部门（存在子部门时返回 `40900`） |

- **请求体（POST / PUT）**：
  ```json
  {
    "parentId": 100101,
    "deptName": "机加工车间组",
    "sortOrder": 1,
    "status": "ACTIVE"
  }
  ```
- **树节点（`DeptTreeVO`）**：`id`, `parentId`, `ancestors`, `deptName`, `sortOrder`, `status`, `children: DeptTreeVO[]`。

### 2.3 用户管理（`/api/v1/system/users`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/system/users` | `system:user:view` | 分页查询（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `keyword`, `deptId`） |
| `POST` | `/api/v1/system/users` | `system:user:create` | 新增用户并绑定角色，返回 `id` |
| `PUT` | `/api/v1/system/users/{id}` | `system:user:update` | 更新用户与角色（`password` 可选） |
| `PUT` | `/api/v1/system/users/{id}/reset-password` | `system:user:update` | 管理员重置用户密码 |
| `DELETE` | `/api/v1/system/users/{id}` | `system:user:delete` | 删除用户 |

- **请求体（POST / PUT）**：
  ```json
  {
    "deptId": 100102,
    "username": "zhangsan",
    "password": "Password@123",
    "realName": "张三",
    "phone": "13800138000",
    "email": "zhangsan@nexus-erp.local",
    "status": "ACTIVE",
    "roleIds": [100102]
  }
  ```
- **重置密码请求体（`PUT /{id}/reset-password`）**：
  ```json
  { "newPassword": "Password@123" }
  ```
- **列表项（`UserVO`）**：`id`, `tenantId`, `deptId`, `username`, `realName`, `phone`, `email`, `status`, `roleIds: number[]`, `createdAt`。

### 2.4 角色与权限管理（`/api/v1/system/roles` & `/api/v1/system/permissions`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/system/roles` | `system:role:view` | 查询当前租户全部角色 |
| `GET` | `/api/v1/system/roles/{id}/permissions` | `system:role:view` | 查询角色已绑定的权限 ID 列表（`number[]`） |
| `POST` | `/api/v1/system/roles` | `system:role:create` | 新增角色（可同时传 `permissionIds`），返回 `id` |
| `PUT` | `/api/v1/system/roles/{id}` | `system:role:update` | 更新角色与权限 |
| `PUT` | `/api/v1/system/roles/{id}/permissions` | `system:role:update` | 单独覆盖分配权限（Body: `number[]`） |
| `DELETE` | `/api/v1/system/roles/{id}` | `system:role:delete` | 删除角色 |
| `GET` | `/api/v1/system/permissions` | `system:role:view` | 查询全局权限字典列表（`SysPermission[]`） |

- **角色请求体（POST / PUT）**：
  ```json
  {
    "roleCode": "PROD_MGR",
    "roleName": "生产经理",
    "dataScope": "DEPT_AND_SUB",
    "status": "ACTIVE",
    "permissionIds": [1001, 1005, 1101]
  }
  ```
  - `dataScope` 枚举：`ALL` / `DEPT_AND_SUB` / `DEPT_ONLY` / `SELF`。

### 2.5 操作审计日志（`/api/v1/system/operation-logs`）
- **接口**：`GET /api/v1/system/operation-logs`
- **权限码**：`system:log:view`
- **Query**：`pageNum`, `pageSize`, `module`（可选，如 `system`/`master`）, `status`（可选：`SUCCESS`/`FAILED`）
- **记录字段（`SysOperationLog`）**：`id`, `tenantId`, `userId`, `deptId`, `module`, `action`, `method`, `requestParams`（已脱敏）, `status`, `errorMsg`, `costMs`, `ip`, `createdAt`。

---

## 3. 工厂主数据（`/api/v1/system`）

### 3.1 车间管理（`/api/v1/system/workshops`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/system/workshops` | `master:workshop:view` | 分页查询（Query: `pageNum`, `pageSize`, `keyword`, `status`） |
| `GET` | `/api/v1/system/workshops/options` | `master:workshop:view` | 获取启用状态的车间下拉列表（`MdWorkshop[]`） |
| `POST` | `/api/v1/system/workshops` | `master:workshop:create` | 新增车间，返回 `id` |
| `PUT` | `/api/v1/system/workshops/{id}` | `master:workshop:update` | 更新车间 |
| `DELETE` | `/api/v1/system/workshops/{id}` | `master:workshop:delete` | 删除车间（存在关联产线时返回 `40900`） |

- **请求体（POST / PUT）**：
  ```json
  {
    "workshopCode": "WS-01",
    "workshopName": "一号总装车间",
    "managerId": 100101,
    "status": "ACTIVE"
  }
  ```
- **实体字段（`MdWorkshop`）**：`id`, `tenantId`, `workshopCode`, `workshopName`, `managerId`, `status`, `createdAt`, `updatedAt`。

### 3.2 生产线管理（`/api/v1/system/production-lines`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/system/production-lines` | `master:line:view` | 分页查询（Query: `pageNum`, `pageSize`, `workshopId`, `keyword`, `status`） |
| `GET` | `/api/v1/system/production-lines/options` | `master:line:view` | 获取启用产线列表（支持按 `workshopId` 联动过滤） |
| `POST` | `/api/v1/system/production-lines` | `master:line:create` | 新增产线，返回 `id` |
| `PUT` | `/api/v1/system/production-lines/{id}` | `master:line:update` | 更新产线 |
| `DELETE` | `/api/v1/system/production-lines/{id}` | `master:line:delete` | 删除产线（存在关联设备时返回 `40900`） |

- **请求体（POST / PUT）**：
  ```json
  {
    "workshopId": 1000001,
    "lineCode": "LINE-A",
    "lineName": "A 装配产线",
    "status": "ACTIVE"
  }
  ```
- **实体字段（`MdProductionLine`）**：`id`, `tenantId`, `workshopId`, `lineCode`, `lineName`, `status`, `createdAt`, `updatedAt`。

### 3.3 设备档案管理（`/api/v1/system/equipments`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/system/equipments` | `master:equipment:view` | 分页查询（Query: `pageNum`, `pageSize`, `workshopId`, `lineId`, `keyword`, `status`） |
| `POST` | `/api/v1/system/equipments` | `master:equipment:create` | 新增设备（校验产线归属车间），返回 `id` |
| `PUT` | `/api/v1/system/equipments/{id}` | `master:equipment:update` | 更新设备档案 |
| `PATCH` | `/api/v1/system/equipments/{id}/status` | `master:equipment:update` | 快速更新设备状态（Query: `status`） |
| `DELETE` | `/api/v1/system/equipments/{id}` | `master:equipment:delete` | 删除设备 |

- **请求体（POST / PUT）**：
  ```json
  {
    "workshopId": 1000001,
    "lineId": 1000002,
    "deviceCode": "EQ-CNC-01",
    "deviceName": "数控加工中心 01",
    "deviceType": "CNC",
    "model": "VMC-850",
    "status": "IDLE"
  }
  ```
  - `status` 枚举：`RUNNING` / `IDLE` / `MAINTENANCE` / `FAULT`。
- **实体字段（`MdEquipment`）**：`id`, `tenantId`, `workshopId`, `lineId`, `deviceCode`, `deviceName`, `deviceType`, `model`, `status`, `createdAt`, `updatedAt`。

---

## 4. 物料与库存管理（`/api/v1/inventory`）

### 4.1 物料 / SKU 主数据（`/api/v1/inventory/items`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/inventory/items` | `inventory:item:view` | 分页查询（Query: `pageNum`, `pageSize`, `itemType`, `keyword`, `status`） |
| `GET` | `/api/v1/inventory/items/options` | `inventory:item:view` | 获取启用物料下拉列表（Query: `itemType` 可选） |
| `GET` | `/api/v1/inventory/items/{id}` | `inventory:item:view` | 查询单个物料详情 |
| `POST` | `/api/v1/inventory/items` | `inventory:item:create` | 新增物料（自动初始化库存为 0），返回 `id` |
| `PUT` | `/api/v1/inventory/items/{id}` | `inventory:item:update` | 更新物料信息 |
| `DELETE` | `/api/v1/inventory/items/{id}` | `inventory:item:delete` | 删除物料（当前实物库存 > 0 时返回 `40900`） |

- **请求体（POST / PUT）**：
  ```json
  {
    "itemCode": "FG-MOTOR-01",
    "itemName": "伺服电机标准型",
    "itemType": "FINISHED",
    "category": "电机",
    "unit": "PCS",
    "spec": "220V 750W",
    "standardCost": 120.0000,
    "salePrice": 260.0000,
    "safetyStock": 50.0000,
    "defaultSupplierId": null,
    "status": "ACTIVE"
  }
  ```
  - `itemType` 枚举：`RAW_MATERIAL`（原材料）/ `SEMI_FINISHED`（半成品）/ `FINISHED`（成品）。
- **实体字段（`InvItem`）**：`id`, `tenantId`, `itemCode`, `itemName`, `itemType`, `category`, `unit`, `spec`, `standardCost`, `salePrice`, `safetyStock`, `defaultSupplierId`, `status`, `createdAt`, `updatedAt`。

### 4.2 库存总览、预警、流水与手工调整（`/api/v1/inventory/stocks`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/inventory/stocks` | `inventory:stock:view` | 分页查询库存总览（Query: `pageNum`, `pageSize`, `itemType`, `keyword`, `onlyBelowSafety`） |
| `GET` | `/api/v1/inventory/stocks/alerts` | `inventory:stock:view` | 查询全部低于安全库存的预警清单（Query: `itemType`, `keyword`） |
| `GET` | `/api/v1/inventory/stocks/txns` | `inventory:stock:view` | 分页查询出入库流水账（Query: `pageNum`, `pageSize`, `itemId`, `txnType`, `refNo`） |
| `POST` | `/api/v1/inventory/stocks/inbound` | `inventory:stock:adjust` | 手工入库（用于期初建账或手工补录） |
| `POST` | `/api/v1/inventory/stocks/outbound` | `inventory:stock:adjust` | 手工出库（可用库存不足返回 `40901`） |

- **库存总览项（`StockBalanceVO`）**：
  ```json
  {
    "itemId": 1000001,
    "itemCode": "FG-MOTOR-01",
    "itemName": "伺服电机标准型",
    "itemType": "FINISHED",
    "category": "电机",
    "unit": "PCS",
    "standardCost": 120.0000,
    "safetyStock": 50.0000,
    "totalQty": 100.0000,
    "lockedQty": 20.0000,
    "availableQty": 80.0000,
    "belowSafety": false
  }
  ```
- **手工出入库请求体（POST `/inbound` & `/outbound`）**：
  ```json
  {
    "itemId": 1000001,
    "qty": 100,
    "unitCost": 120.00,
    "remark": "期初入库"
  }
  ```
- **出入库流水字段（`InvStockTxn`）**：`id`, `txnNo`, `itemId`, `txnType`（`PURCHASE_IN`/`PROD_PICK`/`PROD_IN`/`SALES_OUT`/`SALES_RETURN_IN`/`STOCKTAKE_GAIN`/`STOCKTAKE_LOSS`/`MANUAL_IN`/`MANUAL_OUT`）, `qtyDelta`, `beforeQty`, `afterQty`, `unitCostSnapshot`, `refType`, `refId`, `refNo`, `remark`, `createdBy`, `createdAt`。

### 4.3 库存盘点单（`/api/v1/inventory/stocktakes`）

状态机：`DRAFT → PENDING_APPROVAL → APPROVED / REJECTED`（驳回后可重新提交；审批通过自动按盈亏差额生成 `STOCKTAKE_GAIN` / `STOCKTAKE_LOSS` 流水并调整库存）。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/inventory/stocktakes` | `inventory:stocktake:view` | 分页查询盘点单（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `status`, `keyword`） |
| `GET` | `/api/v1/inventory/stocktakes/{id}` | `inventory:stocktake:view` | 查询盘点单详情（返回 `{ stocktake, items }`） |
| `POST` | `/api/v1/inventory/stocktakes` | `inventory:stocktake:create` | 创建盘点草稿（自动快照当前账面数量与盈亏差额），返回 `id` |
| `POST` | `/api/v1/inventory/stocktakes/{id}/submit` | `inventory:stocktake:create` | 提交审批（`DRAFT/REJECTED → PENDING_APPROVAL`） |
| `POST` | `/api/v1/inventory/stocktakes/{id}/approve` | `inventory:stocktake:approve` | 审批通过并自动调账 |
| `POST` | `/api/v1/inventory/stocktakes/{id}/reject` | `inventory:stocktake:approve` | 驳回（Query: `remark` 可选） |

- **创建盘点单请求体（POST）**：
  ```json
  {
    "remark": "月末盘点",
    "items": [
      { "itemId": 1000001, "actualQty": 65 }
    ]
  }
  ```
- **盘点单明细字段（`InvStocktakeItem`）**：`id`, `stocktakeId`, `itemId`, `bookQty`, `actualQty`, `diffQty`, `unitCostSnapshot`, `createdAt`。

---

## 5. 采购管理（`/api/v1/procurement`）

### 5.1 供应商档案（`/api/v1/procurement/suppliers`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/procurement/suppliers` | `procurement:supplier:view` | 分页查询（Query: `pageNum`, `pageSize`, `keyword`, `status`） |
| `GET` | `/api/v1/procurement/suppliers/options` | `procurement:supplier:view` | 获取启用供应商下拉列表（`PurSupplier[]`） |
| `POST` | `/api/v1/procurement/suppliers` | `procurement:supplier:create` | 新增供应商，返回 `id` |
| `PUT` | `/api/v1/procurement/suppliers/{id}` | `procurement:supplier:update` | 更新供应商 |
| `DELETE` | `/api/v1/procurement/suppliers/{id}` | `procurement:supplier:delete` | 删除供应商 |

- **请求体（POST / PUT）**：
  ```json
  {
    "supplierCode": "SUP-STEEL-01",
    "supplierName": "宝钢特种钢材",
    "contactName": "李经理",
    "phone": "13900001111",
    "address": "上海市宝山区",
    "paymentTermsDays": 45,
    "status": "ACTIVE"
  }
  ```
- **实体字段（`PurSupplier`）**：`id`, `tenantId`, `supplierCode`, `supplierName`, `contactName`, `phone`, `address`, `paymentTermsDays`, `status`, `createdAt`, `updatedAt`。

### 5.2 采购订单（`/api/v1/procurement/orders`）

状态机：`DRAFT → PENDING_APPROVAL → APPROVED / REJECTED → PARTIAL_RECEIVED → COMPLETED`（未入库前 `DRAFT`/`REJECTED`/`APPROVED` 可 `CANCELLED`）。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/procurement/orders` | `procurement:po:view` | 分页查询（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `supplierId`, `status`, `keyword`） |
| `GET` | `/api/v1/procurement/orders/{id}` | `procurement:po:view` | 查询采购单详情（返回 `{ order, items }`） |
| `POST` | `/api/v1/procurement/orders` | `procurement:po:create` | 创建采购单草稿，返回 `id` |
| `PUT` | `/api/v1/procurement/orders/{id}` | `procurement:po:update` | 编辑草稿/已驳回采购单 |
| `POST` | `/api/v1/procurement/orders/{id}/submit` | `procurement:po:create` | 提交审批（`DRAFT/REJECTED → PENDING_APPROVAL`） |
| `POST` | `/api/v1/procurement/orders/{id}/approve` | `procurement:po:approve` | 审批通过（`PENDING_APPROVAL → APPROVED`） |
| `POST` | `/api/v1/procurement/orders/{id}/reject` | `procurement:po:approve` | 驳回（Query: `remark` 可选） |
| `POST` | `/api/v1/procurement/orders/{id}/cancel` | `procurement:po:update` | 取消采购单 |

- **请求体（POST / PUT）**：
  ```json
  {
    "supplierId": 1000001,
    "expectedDate": "2027-01-15",
    "remark": "首批原料采购",
    "items": [
      { "itemId": 1000002, "orderQty": 100, "unitPrice": 25.00 }
    ]
  }
  ```
- **单头字段（`PurOrder`）**：`id`, `poNo`, `supplierId`, `deptId`, `ownerId`, `sourceType`（`MANUAL`/`MRP`）, `sourceRefId`, `totalAmount`, `status`, `expectedDate`, `approvedBy`, `approvedAt`, `remark`, `createdAt`。
- **明细字段（`PurOrderItem`）**：`id`, `poId`, `itemId`, `orderQty`, `receivedQty`, `unitPrice`, `amount`。

### 5.3 采购入库与供应商对账（`/api/v1/procurement/receipts`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/procurement/receipts` | `procurement:receipt:view` | 分页查询采购入库单（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `supplierId`, `poId`, `keyword`） |
| `GET` | `/api/v1/procurement/receipts/{id}` | `procurement:receipt:view` | 查询入库单详情（返回 `{ receipt, items }`） |
| `POST` | `/api/v1/procurement/receipts` | `procurement:receipt:create` | 采购分批收货入库（自动校验剩余可收数、入库存、更新 PO 状态），返回 `id` |
| `GET` | `/api/v1/procurement/receipts/reconciliation` | `procurement:receipt:view` | 供应商对账汇总（Query: `supplierId` 可选） |

- **分批入库请求体（POST）**：
  ```json
  {
    "poId": 1000003,
    "remark": "第一批到货",
    "items": [
      { "poItemId": 1000004, "receiveQty": 40 }
    ]
  }
  ```
- **供应商对账汇总项（`SupplierReconciliationVO`）**：
  ```json
  {
    "supplierId": 1000001,
    "supplierCode": "SUP-STEEL-01",
    "supplierName": "宝钢特种钢材",
    "orderCount": 1,
    "totalOrderAmount": 2500.00,
    "receiptCount": 2,
    "totalReceivedAmount": 2500.00,
    "pendingReceiveAmount": 0.00
  }
  ```

---

## 6. 生产管理（`/api/v1/production`）

### 6.1 多层级 BOM 管理（`/api/v1/production/boms`）

支持「成品 → 半成品 → 原材料」多层级维护；创建/更新时自动执行 DFS 环路检测（存在环路返回 `40003`）。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/production/boms` | `production:bom:view` | 分页查询（Query: `pageNum`, `pageSize`, `productItemId`, `keyword`, `status`） |
| `GET` | `/api/v1/production/boms/{id}` | `production:bom:view` | 查询 BOM 详情（返回 `{ bom, items }`） |
| `GET` | `/api/v1/production/boms/tree/{productItemId}` | `production:bom:view` | 递归查询产品完整多层级 BOM 树（`BomTreeNodeVO`） |
| `POST` | `/api/v1/production/boms` | `production:bom:create` | 新增 BOM，返回 `id` |
| `PUT` | `/api/v1/production/boms/{id}` | `production:bom:update` | 编辑 BOM（重新执行环路检测） |
| `DELETE` | `/api/v1/production/boms/{id}` | `production:bom:delete` | 删除 BOM |

- **请求体（POST / PUT）**：
  ```json
  {
    "bomCode": "BOM-FG-PUMP",
    "productItemId": 1000009,
    "versionNo": "V1.0",
    "isDefault": true,
    "status": "ACTIVE",
    "remark": "工业水泵标准配方",
    "items": [
      { "materialItemId": 1000006, "qtyPerUnit": 1, "scrapRate": 0.02, "sortOrder": 1 }
    ]
  }
  ```
- **BOM 树节点（`BomTreeNodeVO`）**：`itemId`, `itemCode`, `itemName`, `itemType`, `unit`, `qtyPerUnit`, `scrapRate`, `level`, `children: BomTreeNodeVO[]`。

### 6.2 生产计划与 MRP 展开（`/api/v1/production/plans`）

状态机：`DRAFT → PENDING_APPROVAL → APPROVED / REJECTED → RELEASED → COMPLETED`（未下发前可 `CANCELLED`）。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/production/plans` | `production:plan:view` | 分页查询（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `status`, `keyword`） |
| `GET` | `/api/v1/production/plans/{id}` | `production:plan:view` | 查询计划详情（返回 `{ plan, items }`） |
| `POST` | `/api/v1/production/plans` | `production:plan:create` | 创建生产计划草稿，返回 `id` |
| `POST` | `/api/v1/production/plans/{id}/submit` | `production:plan:create` | 提交审批 |
| `POST` | `/api/v1/production/plans/{id}/approve` | `production:plan:approve` | 审批通过 |
| `POST` | `/api/v1/production/plans/{id}/reject` | `production:plan:approve` | 驳回（Query: `remark` 可选） |
| `POST` | `/api/v1/production/plans/{id}/release` | `production:plan:release` | **下发计划并执行多层 BOM MRP 递归展开**，返回 `MrpResultVO` |
| `POST` | `/api/v1/production/plans/{id}/cancel` | `production:plan:create` | 取消生产计划 |

- **创建计划请求体（POST）**：
  ```json
  {
    "salesOrderId": null,
    "startDate": "2027-01-01",
    "dueDate": "2027-01-20",
    "remark": "100台工业水泵计划",
    "items": [
      { "productItemId": 1000009, "planQty": 100 }
    ]
  }
  ```
- **MRP 展开响应 `data`（`MrpResultVO`）**：
  ```json
  {
    "planId": 1000015,
    "workOrderIds": [1000017, 1000019],
    "purchaseOrderIds": [1000021],
    "rawMaterialShortages": {
      "1000003": 160
    }
  }
  ```

### 6.3 生产工单执行、异常与质检入库（`/api/v1/production/work-orders`）

状态机：`DRAFT → RELEASED → IN_PROGRESS ↔ PAUSED → QC_PENDING → COMPLETED`（领料前 `DRAFT`/`RELEASED` 可 `CANCELLED`）。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/production/work-orders` | `production:wo:view` | 分页查询（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `planId`, `status`, `keyword`） |
| `GET` | `/api/v1/production/work-orders/{id}` | `production:wo:view` | 查询工单全量详情（返回 `{ workOrder, materials, processLogs, exceptions, qcRecords }`） |
| `POST` | `/api/v1/production/work-orders/{id}/release` | `production:wo:execute` | 下发工单（可选绑定车间/产线/设备） |
| `POST` | `/api/v1/production/work-orders/{id}/start` | `production:wo:execute` | 领料开工（扣减直接子料库存；子工单未完工导致半成品不足时返回 `40901`） |
| `POST` | `/api/v1/production/work-orders/{id}/process-logs` | `production:wo:execute` | 登记生产过程报工，返回日志 `id` |
| `POST` | `/api/v1/production/work-orders/{id}/exceptions` | `production:wo:execute` | 登记生产异常（`pauseWorkOrder=true` 或 `CRITICAL` 自动暂停工单），返回异常 `id` |
| `POST` | `/api/v1/production/work-orders/{id}/exceptions/{exceptionId}/resolve` | `production:wo:execute` | 解除异常（无未关闭异常时自动恢复 `IN_PROGRESS`；Query: `resolutionNote`） |
| `POST` | `/api/v1/production/work-orders/{id}/complete` | `production:wo:execute` | 完工报工（`IN_PROGRESS → QC_PENDING`） |
| `POST` | `/api/v1/production/work-orders/{id}/qc` | `production:wo:qc` | 质检入库（合格数入库、报废数记账不入库；全部工单完工自动更新计划为 `COMPLETED`） |
| `POST` | `/api/v1/production/work-orders/{id}/cancel` | `production:wo:execute` | 取消工单 |

- **下发工单请求体（可选）**：`{ "workshopId": 1, "lineId": 2, "equipmentId": 3 }`
- **过程报工请求体**：`{ "stageName": "绕线装配", "outputQty": 80, "remark": "正常" }`
- **异常登记请求体**：`{ "equipmentId": 3, "severity": "CRITICAL", "exceptionType": "OVERHEAT", "description": "主轴温度偏高", "pauseWorkOrder": true }`
- **质检入库请求体**：`{ "inspectedQty": 100, "qualifiedQty": 95, "scrapQty": 5, "defectReason": "外壳划痕" }`（校验 `qualifiedQty + scrapQty == inspectedQty`）

---

## 7. 销售管理（`/api/v1/sales`）

### 7.1 客户档案（`/api/v1/sales/customers`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/sales/customers` | `sales:customer:view` | 分页查询（Query: `pageNum`, `pageSize`, `region`, `keyword`, `status`） |
| `GET` | `/api/v1/sales/customers/options` | `sales:customer:view` | 获取启用客户下拉列表（`SalCustomer[]`） |
| `POST` | `/api/v1/sales/customers` | `sales:customer:create` | 新增客户，返回 `id` |
| `PUT` | `/api/v1/sales/customers/{id}` | `sales:customer:update` | 更新客户 |
| `DELETE` | `/api/v1/sales/customers/{id}` | `sales:customer:delete` | 删除客户 |

- **请求体（POST / PUT）**：
  ```json
  {
    "customerCode": "CUST-EAST-01",
    "customerName": "华东智能装备集团",
    "region": "华东",
    "contactName": "王总",
    "phone": "13811112222",
    "address": "苏州市工业园区",
    "creditDays": 30,
    "status": "ACTIVE"
  }
  ```

### 7.2 销售订单（`/api/v1/sales/orders`）

状态机：`DRAFT → PENDING_APPROVAL → APPROVED / REJECTED → PARTIAL_SHIPPED → SHIPPED → COMPLETED`（未发货前可 `CANCELLED`，取消自动释放已锁库存）。审批通过时按当前可用成品库存自动锁库。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/sales/orders` | `sales:order:view` | 分页查询（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `customerId`, `status`, `keyword`） |
| `GET` | `/api/v1/sales/orders/{id}` | `sales:order:view` | 查询销售订单详情（返回 `{ order, items }`） |
| `POST` | `/api/v1/sales/orders` | `sales:order:create` | 创建销售单草稿，返回 `id` |
| `PUT` | `/api/v1/sales/orders/{id}` | `sales:order:update` | 编辑草稿/已驳回销售单 |
| `POST` | `/api/v1/sales/orders/{id}/submit` | `sales:order:create` | 提交审批 |
| `POST` | `/api/v1/sales/orders/{id}/approve` | `sales:order:approve` | 审批通过并按可用库存锁库 |
| `POST` | `/api/v1/sales/orders/{id}/reject` | `sales:order:approve` | 驳回（Query: `remark` 可选） |
| `POST` | `/api/v1/sales/orders/{id}/cancel` | `sales:order:update` | 取消订单并释放锁定库存 |

- **请求体（POST / PUT）**：
  ```json
  {
    "customerId": 1000001,
    "orderDate": "2026-12-26",
    "dueDate": "2027-01-25",
    "remark": "首批设备采购",
    "items": [
      { "itemId": 1000002, "orderQty": 100, "unitPrice": 200.00 }
    ]
  }
  ```
- **明细字段（`SalOrderItem`）**：`id`, `soId`, `itemId`, `orderQty`, `lockedQty`, `shippedQty`, `returnedQty`, `unitPrice`, `unitCostSnapshot`, `amount`。

### 7.3 销售分批发货与签收（`/api/v1/sales/shipments`）

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/sales/shipments` | `sales:shipment:view` | 分页查询（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `customerId`, `soId`, `status`, `keyword`） |
| `GET` | `/api/v1/sales/shipments/{id}` | `sales:shipment:view` | 查询发货单详情（返回 `{ shipment, items }`） |
| `POST` | `/api/v1/sales/shipments` | `sales:shipment:create` | 分批发货（优先扣减锁定库存，不足部分扣减可用库存；更新订单状态并触发生成应收单），返回 `id` |
| `POST` | `/api/v1/sales/shipments/{id}/sign` | `sales:shipment:create` | 客户签收确认（`SHIPPED → SIGNED`） |

- **分批发货请求体（POST）**：
  ```json
  {
    "soId": 1000003,
    "carrier": "顺丰快运",
    "trackingNo": "SF100001",
    "remark": "第一批发货",
    "items": [
      { "soItemId": 1000004, "shipQty": 40 }
    ]
  }
  ```

### 7.4 销售退货（`/api/v1/sales/returns`）

状态机：`DRAFT → PENDING_APPROVAL → APPROVED / REJECTED`（审批通过后自动退货入库并联动财务抵扣应收）。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/sales/returns` | `sales:return:view` | 分页查询（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `customerId`, `soId`, `status`, `keyword`） |
| `GET` | `/api/v1/sales/returns/{id}` | `sales:return:view` | 查询退货单详情（返回 `{ salesReturn, items }`） |
| `POST` | `/api/v1/sales/returns` | `sales:return:create` | 创建退货草稿，返回 `id` |
| `POST` | `/api/v1/sales/returns/{id}/submit` | `sales:return:create` | 提交审批 |
| `POST` | `/api/v1/sales/returns/{id}/approve` | `sales:return:approve` | 审批通过并回补成品库存 |
| `POST` | `/api/v1/sales/returns/{id}/reject` | `sales:return:approve` | 驳回（Query: `reason` 可选） |

- **创建退货请求体（POST）**：
  ```json
  {
    "soId": 1000003,
    "reason": "包装破损退回",
    "items": [
      { "soItemId": 1000004, "returnQty": 10 }
    ]
  }
  ```

---

## 8. 财务管理与经营分析报表（`/api/v1/finance`）

### 8.1 应收账款、应付账款与收付款核销

- 销售发货自动生成应收账款单（`fin_receivable`，`UNPAID`）；销售退货审批通过自动抵扣未收余额。
- 采购入库自动生成应付账款单（`fin_payable`，`UNPAID`）。
- 支持分批收/付款核销（`UNPAID → PARTIAL_PAID → PAID`）；同一销售订单关联应收全部结清后，订单自动转为 `COMPLETED`。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/finance/receivables` | `finance:ar:view` | 分页查询应收单（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `customerId`, `soId`, `status`, `overdueOnly`, `keyword`） |
| `GET` | `/api/v1/finance/payables` | `finance:ap:view` | 分页查询应付单（受 DataScope 过滤；Query: `pageNum`, `pageSize`, `supplierId`, `poId`, `status`, `overdueOnly`, `keyword`） |
| `GET` | `/api/v1/finance/payments` | `finance:payment:view` | 分页查询收付款核销流水（Query: `pageNum`, `pageSize`, `direction`, `refType`, `refId`） |
| `POST` | `/api/v1/finance/payments/receive` | `finance:payment:create` | 登记应收单收款核销，返回流水 `id` |
| `POST` | `/api/v1/finance/payments/pay` | `finance:payment:create` | 登记应付单付款核销，返回流水 `id` |

- **收/付款核销请求体（POST `/receive` & `/pay`）**：
  ```json
  {
    "refId": 1000050,
    "amount": 20000.00,
    "paymentMethod": "BANK_TRANSFER",
    "paidAt": "2026-12-26T16:00:00",
    "remark": "首笔回款"
  }
  ```
  - `paymentMethod` 枚举：`BANK_TRANSFER` / `ALIPAY` / `WECHAT` / `CASH`；`paidAt` 可选（默认当前时间）。
- **应收单字段（`FinReceivable`）**：`id`, `arNo`, `customerId`, `soId`, `shipmentId`, `totalAmount`, `receivedAmount`, `unpaidAmount`, `dueDate`, `lastPaidAt`, `status`（`UNPAID`/`PARTIAL_PAID`/`PAID`/`CANCELLED`）。
- **应付单字段（`FinPayable`）**：`id`, `apNo`, `supplierId`, `poId`, `receiptId`, `totalAmount`, `paidAmount`, `unpaidAmount`, `dueDate`, `lastPaidAt`, `status`。

### 8.2 经营分析报表（`/api/v1/finance/reports`，适配 ECharts 看板）

所有日期参数格式为 `YYYY-MM-DD`（可选，默认最近 12 个月）。

| 方法 | 路径 | 权限码 | 说明 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/finance/reports/overview` | `finance:report:view` | 经营总览 KPI（Query: `startDate`, `endDate`） |
| `GET` | `/api/v1/finance/reports/trends` | `finance:report:view` | 按日/周/月/季/年趋势序列（Query: `granularity=DAY\|WEEK\|MONTH\|QUARTER\|YEAR`, `startDate`, `endDate`） |
| `GET` | `/api/v1/finance/reports/product-ranking` | `finance:report:view` | 产品销售额与毛利排行（Query: `startDate`, `endDate`, `limit` 默认 `10`） |
| `GET` | `/api/v1/finance/reports/region-distribution` | `finance:report:view` | 地区销售收入与毛利分布（Query: `startDate`, `endDate`） |
| `GET` | `/api/v1/finance/reports/receivable-aging` | `finance:report:view` | 平均回款天数与逾期账龄分布（0-30 / 31-60 / 60+ 天） |

- **经营总览（`ReportOverviewVO`）**：
  ```json
  {
    "procurementCost": 20000.00,
    "productionStandardCost": 90000.00,
    "productionActualMaterialCost": 50000.00,
    "salesRevenue": 100000.00,
    "salesReturnAmount": 0.00,
    "netSalesRevenue": 100000.00,
    "salesCost": 60000.00,
    "grossProfit": 40000.00,
    "grossMarginPct": 40.00,
    "arTotalUnpaid": 0.00,
    "apTotalUnpaid": 0.00,
    "avgCollectionDays": 0.00
  }
  ```
- **趋势点（`ReportTrendPointVO`）**：`{ "period": "2026-12", "procurementCost": 20000.00, "salesRevenue": 100000.00, "grossProfit": 40000.00 }`
- **产品排行（`ProductRankingVO`）**：`itemId`, `itemCode`, `itemName`, `shippedQty`, `salesRevenue`, `salesCost`, `grossProfit`, `grossMarginPct`
- **地区分布（`RegionDistributionVO`）**：`region`, `orderCount`, `salesRevenue`, `grossProfit`
- **回款账龄（`ReceivableAgingVO`）**：`avgCollectionDays`, `totalUnpaid`, `notOverdueAmount`, `overdue0To30Days`, `overdue31To60Days`, `overdueOver60Days`
