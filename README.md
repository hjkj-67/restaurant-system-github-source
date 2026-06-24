# 臻膳管家 · 餐厅管理系统

基于 **Spring Boot 4 + Vue 3** 的前后端分离 Web 全栈项目，面向餐厅日常运营场景，提供服务员端点单收款与店长端经营管理能力。

## 功能概览

| 端 | 入口 | 功能 |
|---|---|---|
| 门户 | `/` | 服务员端 / 店长端入口 |
| 服务员端 | `/waiter/` | 前庭点单（选桌、设人数、加菜、清台）、收款 |
| 店长端 | `/manager/` | 营业统计、收款、菜品管理、会员管理、桌位管理 |

**典型业务流程：** 选桌开台 → 前庭点菜 → 收款结账 → 店长端查看营业与菜品销量。

## 技术栈

| 层次 | 技术 |
|---|---|
| 前端 | Vue 3、Vite 8、原生 fetch |
| 后端 | Spring Boot 4.0.6、JdbcTemplate |
| 数据库 | H2 文件库（MySQL 兼容模式） |
| 认证 | PBKDF2 密码哈希，`app_user.role` 区分 WAITER / MANAGER |
| 部署 | 前端 build 后拷贝至 `src/main/resources/static/`，Maven 打包为单 JAR |

## 环境要求

- **JDK 17+**
- **Maven 3.9+**（或使用项目自带 `mvnw.cmd`）
- **Node.js 18+**（仅前端开发/构建时需要）

## 快速启动

### 方式一：IDEA 运行（开发推荐）

1. 用 IntelliJ IDEA 打开项目根目录
2. 等待 Maven 依赖下载完成
3. 运行 `com.example.demo.DemoApplication`
4. 确认 Run Configuration 的 **Working directory** 为项目根目录
5. 浏览器访问 [http://localhost:8080](http://localhost:8080)

### 方式二：Maven 命令

```bash
# Windows
.\mvnw.cmd spring-boot:run

# 或先打包再运行
.\mvnw.cmd package -DskipTests
java -jar target\demo-0.0.1-SNAPSHOT.jar
```

### 方式三：批处理脚本

```bash
.\run-restaurant.bat
```

> 需先执行 `mvnw package` 生成 JAR。

## 访问地址

| 页面 | URL |
|---|---|
| 门户首页 | http://localhost:8080/ |
| 服务员端 | http://localhost:8080/waiter/ |
| 店长端 | http://localhost:8080/manager/ |
| H2 控制台 | http://localhost:8080/h2-console |

首次使用需在对应端 **注册账号**（服务员选 WAITER，店长选 MANAGER），同一用户名不可跨角色混用。

## 前端开发

开发模式下 Vite 将 `/api` 代理到后端 8080：

```bash
cd frontend
npm install
npm run dev
```

访问 [http://localhost:5173](http://localhost:5173) 进行前端联调。

生产构建并部署到 Spring Boot：

```bash
cd frontend
npm run build
# 将 frontend/dist 下产物复制到 src/main/resources/static/
.\mvnw.cmd package -DskipTests
```

## 数据库

- **类型：** H2 文件数据库
- **文件位置：** `data/restaurant.mv.db`（相对项目根目录）
- **账号：** `sa`，密码留空

### H2 Console 登录

| 项 | 值 |
|---|---|
| JDBC URL | `jdbc:h2:file:./data/restaurant` |
| User Name | `sa` |
| Password | （空） |

> Spring Boot 4 需依赖 `spring-boot-h2console` 才能访问控制台（已在 `pom.xml` 中配置）。

### IDEA Database 连接

**应用未启动时（文件模式）：**

```
jdbc:h2:file:C:/你的项目路径/data/restaurant;MODE=MySQL;DATABASE_TO_UPPER=false
```

**应用已启动时（TCP 模式，避免文件锁）：**

```
jdbc:h2:tcp://localhost:9092/C:/你的项目路径/data/restaurant;MODE=MySQL;DATABASE_TO_UPPER=false
```

## 项目结构

```
restaurant-system-github-source/
├── frontend/                    # Vue 3 前端源码
│   ├── waiter/WaiterApp.vue     # 服务员端
│   ├── manager/ManagerApp.vue   # 店长端
│   ├── shared/                  # API、支付、菜单等公共模块
│   └── public/dishes/           # 菜品图片
├── src/main/java/com/example/demo/
│   ├── DemoApplication.java
│   └── restaurant/              # 餐厅业务（Controller / Service / Model）
├── src/main/resources/
│   ├── application.properties
│   ├── schema.sql               # 建表脚本
│   ├── data.sql                 # 初始菜品数据
│   └── static/                  # 前端构建产物（运行时静态资源）
├── data/                        # H2 数据库文件（运行时生成）
├── scripts/                     # 文档生成、图片下载等脚本
├── pom.xml
└── mvnw.cmd
```

## 核心数据表

| 表名 | 说明 |
|---|---|
| `restaurant_table` | 桌位（区域、座位数、状态、用餐人数） |
| `menu_item` | 菜品（中/西餐、分类、价格、图片） |
| `dining_order` | 就餐订单 |
| `order_item` | 订单明细（含菜名/单价快照） |
| `payment_record` | 收款记录 |
| `restaurant_member` | 会员 |
| `member_recharge_record` | 充值记录 |
| `member_balance_log` | 余额流水 |
| `member_points_log` | 积分流水 |
| `app_user` | 登录用户（role: WAITER / MANAGER） |

## 主要 API

### 认证

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录 |

### 餐厅业务

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/restaurant/dashboard` | 桌位 + 菜单 + 当前订单 |
| GET | `/api/restaurant/overview` | 营业概览（营收、销量） |
| PUT | `/api/restaurant/tables/{id}/guests` | 设置用餐人数 |
| POST | `/api/restaurant/order-items` | 加菜 |
| DELETE | `/api/restaurant/tables/{id}/order-items/{lineId}` | 删菜 |
| POST | `/api/restaurant/tables/{id}/clear` | 清台 |
| POST | `/api/restaurant/payments` | 收款 |
| GET | `/api/restaurant/payments` | 收款记录 |
| POST/PUT/DELETE | `/api/restaurant/menu-items` | 菜品增改下架 |
| POST/DELETE | `/api/restaurant/tables` | 桌位增删 |
| GET/POST | `/api/restaurant/members*` | 会员查询、开卡、充值 |

## 常见问题

**端口 8080 被占用**

```bash
# Windows 查看占用进程
netstat -ano | findstr :8080
```

**服务员端修改用餐人数报 403**

前端 Vite 开发模式（5173）跨域请求 PUT 接口时，需确保 `CorsConfig` 已允许 `PUT` 方法，并重启后端。

**H2 Console 白屏 / Whitelabel Error**

Spring Boot 4 必须引入 `spring-boot-h2console` 依赖；修改 `pom.xml` 后需 Reload Maven 并重启应用。

**数据库表为空**

确认 `application.properties` 中 `spring.sql.init.mode=always`，且从项目根目录启动应用。

## 许可证

课程设计 / 学习用途项目。
