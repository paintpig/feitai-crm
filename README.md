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

本地初始管理员：

```text
用户名：admin
密码：Admin@123456
```

首次登录后建议修改初始密码。数据库密码和 JWT 密钥从
`backend/.env` 读取，该文件不会提交到 Git。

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
.\mvnw.cmd clean package

cd ..\frontend
npm run build
```

