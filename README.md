# feitai-crm

一个最小可运行的 Java 后端 + Vue 前端项目骨架。

## 技术栈

- 后端：Java 8、Spring Boot 2.7.18、Maven Wrapper
- 前端：Vue 3、Vite

## 项目结构

```text
feitai-crm/
├── backend/   # Spring Boot API
└── frontend/  # Vue 3 单页应用
```

## 人员权限模块

当前版本包含：

- JWT 登录与接口权限校验
- 公司、部门、小组树形组织
- 岗位与员工任职管理
- 员工档案与登录账号一体化创建
- 角色、菜单、操作、接口和字段权限资源
- 角色权限分配
- 用户角色、组织数据范围和有效期授权
- 员工列表组织数据范围过滤
- 工作台统计

管理员初始密码通过本地环境变量
`FEITAI_BOOTSTRAP_ADMIN_PASSWORD` 配置，不再使用固定默认密码。
本地配置放在 `backend/.env.local`，该文件不会提交到 Git。
管理员首次登录或初始密码被自动轮换后，必须先完成改密才能访问业务页面。
数据库密码和 JWT 密钥从 `backend/.env` 读取。

## 数据初始化

系统不再通过 `DataInitializer` 写入业务和基础资料，初始化数据全部由数据库
脚本维护：

- `backend/src/main/resources/db/migration`：所有环境必须执行的结构迁移和系统
  基础数据，包括组织、岗位、权限资源、内置角色等。
- `backend/src/main/resources/db/demo`：仅在
  `APP_BOOTSTRAP_SAMPLE_DATA_ENABLED=true` 时加载的演示数据，包括示例物料、
  往来单位、BOM、期初库存、设备和备件。
- `AdminAccountBootstrap`：仅负责从环境变量创建或轮换管理员账号、对密码进行
  BCrypt 加密并确保超级管理员授权，不再维护任何业务初始化数据。

后续调整菜单、权限或系统基础数据时，应新增 Flyway 版本迁移；演示资料可调整
`R__demo_data.sql`，开发与测试环境会自动重新校验并幂等执行。

## 本地运行

### 后端

需要 JDK 8 或更高版本。首次运行 `mvnw` 时会自动下载 Maven。
也可以直接在 IntelliJ IDEA 中打开 `backend/pom.xml` 并使用 IDE 自带 Maven。

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

接口地址：<http://localhost:8080/api/health>

### 前端

需要 Node.js 18 或更高版本。

```powershell
cd frontend
npm install
npm run dev
```

页面地址：<http://localhost:5173>

开发服务器会将 `/api` 请求代理到 `http://localhost:8080`。

## 构建

```powershell
cd backend
.\mvnw.cmd clean package -DskipTests

cd ..\frontend
npm run build
```

## 自动化测试

后端集成测试必须使用隔离的测试数据库，不会连接或清理本地开发库
`feitai_erp`。在 Windows 本机可运行：

```powershell
cd backend
.\scripts\test-with-isolated-mysql.ps1
```

该脚本会在临时目录启动独立 MySQL 实例，默认使用 `3307` 端口，从空库执行
全部 Flyway 迁移并运行测试，完成后自动关闭并清理临时实例。

前端质量门禁：

```powershell
cd frontend
npm ci
npm run lint
npm run test:unit
npm run test:e2e
npm run build
```

`npm run test:e2e` 使用本机 Chrome，不依赖预先下载的 Playwright 浏览器。
GitHub Actions 工作流位于 `.github/workflows/ci.yml`，最终以
`Required gate` 聚合后端、前端质量和端到端测试结果。

