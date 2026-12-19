# MiniMall · 小型电商平台

一个可以直接运行的小型电商平台：**Spring Boot 4 + MySQL 8 + 原生前端单页应用**。
包含用户注册登录、商品浏览搜索、购物车、收货地址、下单支付、订单流转、管理员后台等完整购物链路，
前后端同源部署，启动一个 jar 即可访问。

![首页](docs/screenshot-home.png)

## 功能一览

| 模块 | 功能 |
| --- | --- |
| 用户 | 注册、登录（JWT）、查看当前用户；密码使用 PBKDF2-HMAC-SHA256 加盐哈希存储 |
| 商品 | 首页分页浏览、关键词搜索、分类筛选、销量/价格排序、商品详情 |
| 购物车 | 加入购物车（同商品合并数量）、修改数量、删除、清空、金额小计 |
| 收货地址 | 新增、编辑、删除、设为默认；每个用户至少保留一个默认地址 |
| 订单 | 购物车结算 / 立即购买、模拟支付、取消订单、确认收货、订单列表与状态筛选 |
| 管理后台 | 商品管理（新增/编辑/上下架/删除）、分类管理、订单管理（发货） |
| 前端页面 | 响应式单页应用：首页、商品详情、购物车、结算弹窗、我的订单、地址管理、管理后台 |

订单状态机：

```
待支付 PENDING_PAYMENT ──支付──▶ 待发货 PAID ──管理员发货──▶ 待收货 SHIPPED ──确认收货──▶ 已完成 COMPLETED
        │
        └──取消（用户，仅待支付）──▶ 已取消 CANCELLED（库存归还）
```

## 技术栈

- **Java 21**（本机 JDK 25 可直接构建运行），**Spring Boot 4.1.1**（Web、Validation、JDBC）
- **MySQL 8.0** 作为数据库；数据访问使用 `JdbcTemplate`，SQL 清晰可控
- 鉴权：轻量 JWT（HS256）自实现 + 拦截器 + `@RequireLogin` / `@RequireAdmin` 注解
- 前端：原生 HTML / CSS / JavaScript，无构建步骤，由 Spring Boot 静态资源直接托管
- 测试：JUnit 5 + 真实 HTTP 集成测试（H2 MySQL 模式），含并发防超卖测试

## 目录结构

```
mini-mall/
├── pom.xml
├── sql/init.sql                     # 建库、建业务账号（用 root 执行一次）
├── scripts/smoke_test.py            # 端到端冒烟测试脚本（仅依赖 Python 标准库）
├── docs/                            # 界面截图
└── src/
    ├── main/java/com/minimall/
    │   ├── common/                  # 统一响应、错误码、异常处理、JWT、口令哈希、鉴权拦截器
    │   ├── config/                  # WebMvc 配置（拦截器、参数解析器）
    │   ├── user/                    # 用户与登录注册
    │   ├── category/                # 分类
    │   ├── product/                 # 商品
    │   ├── cart/                    # 购物车
    │   ├── address/                 # 收货地址
    │   ├── order/                   # 订单与状态流转
    │   └── init/DataInitializer.java# 首次启动写入演示数据
    ├── main/resources/
    │   ├── application.yml
    │   ├── db/schema.sql            # 建表脚本（应用启动时自动执行，可重复执行）
    │   └── static/                  # 前端页面（index.html / app.js / styles.css）
    └── test/java/com/minimall/      # 集成测试与并发测试
```

## 快速开始

### 1. 准备数据库（只需一次）

需要本机已安装并启动 MySQL 8。用 root 执行初始化脚本，创建 `mini_mall` 库和业务账号 `mall / Mall@2026dev`：

```bash
mysql -h127.0.0.1 -uroot -p < sql/init.sql
```

> 表结构由应用启动时自动执行 `db/schema.sql` 创建；首次启动会自动写入演示账号、5 个分类和 14 个商品。

### 2. 启动应用

```bash
# 方式一：Maven 直接运行
mvn spring-boot:run

# 方式二：打包后运行
mvn -DskipTests package
java -jar target/mini-mall-1.0.0.jar
```

启动后打开浏览器访问：<http://localhost:8080>

### 3. 演示账号

| 角色 | 用户名 | 密码 | 说明 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `Admin@123` | 可进入「管理后台」管理商品、分类、订单发货 |
| 普通用户 | `demo` | `Demo@123` | 可直接体验浏览、加购、下单、支付、收货 |

也可以直接在页面上注册新账号。

### 配置项（环境变量）

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_USERNAME` | `mall` | 数据库用户名 |
| `DB_PASSWORD` | `Mall@2026dev` | 数据库密码 |
| `JWT_SECRET` | 开发用默认值 | JWT 签名密钥，长度至少 32 字符，生产环境务必修改 |
| `server.port` | `8080` | 可通过 `--server.port=9090` 覆盖 |

## 界面预览

| 商品详情 | 确认订单 |
| --- | --- |
| ![商品详情](docs/screenshot-product.png) | ![确认订单](docs/screenshot-checkout.png) |

| 管理后台 |
| --- |
| ![管理后台](docs/screenshot-admin.png) |

## REST API

统一响应格式：`{ "code": 0, "message": "ok", "data": ... }`，`code != 0` 表示业务错误（HTTP 状态码同时具备语义：400 / 401 / 403 / 404 / 409 / 500）。
需要登录的接口在请求头携带 `Authorization: Bearer <token>`。

### 认证与公开接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/register` | 注册并返回令牌 `{username, password, nickname?}` |
| POST | `/api/auth/login` | 登录 `{username, password}` |
| GET | `/api/auth/me` | 当前登录用户（需登录） |
| GET | `/api/categories` | 分类列表 |
| GET | `/api/products` | 商品分页：`keyword`、`categoryId`、`sort`(latest/sales_desc/price_asc/price_desc)、`page`、`size` |
| GET | `/api/products/{id}` | 在售商品详情 |

### 用户接口（需登录）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/cart` | 查看购物车 |
| POST | `/api/cart/items` | 加入购物车 `{productId, quantity}` |
| PUT | `/api/cart/items/{id}` | 修改数量 `{quantity}` |
| DELETE | `/api/cart/items/{id}` | 删除购物车商品 |
| DELETE | `/api/cart` | 清空购物车 |
| GET / POST | `/api/addresses` | 地址列表 / 新增地址 |
| PUT / DELETE | `/api/addresses/{id}` | 修改 / 删除地址 |
| POST | `/api/orders` | 立即购买 `{items:[{productId, quantity}], addressId? 或 receiver+phone+address, remark?}` |
| POST | `/api/orders/from-cart` | 购物车结算（清空购物车）`{addressId? 或收货信息, remark?}` |
| GET | `/api/orders` | 我的订单分页：`status`、`page`、`size` |
| GET | `/api/orders/{id}` | 订单详情 |
| POST | `/api/orders/{id}/pay` | 模拟支付 |
| POST | `/api/orders/{id}/cancel` | 取消订单（仅待支付） |
| POST | `/api/orders/{id}/confirm` | 确认收货（仅待收货） |

### 管理接口（需管理员）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET / POST | `/api/admin/categories` | 分类列表 / 新增 |
| PUT / DELETE | `/api/admin/categories/{id}` | 修改 / 删除（分类下有商品时拒绝） |
| GET / POST | `/api/admin/products` | 商品列表（含下架，支持 `keyword`、`categoryId`、`status`）/ 新增 |
| GET / PUT / DELETE | `/api/admin/products/{id}` | 详情 / 修改 / 删除 |
| POST | `/api/admin/products/{id}/on-sale`、`/off-sale` | 上架 / 下架 |
| GET | `/api/admin/orders` | 全部订单分页：`status`、`page`、`size` |
| GET | `/api/admin/orders/{id}` | 订单详情 |
| POST | `/api/admin/orders/{id}/ship` | 发货（仅待发货） |

### 示例

```bash
# 登录（管理员）
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"Admin@123"}'

# 商品列表
curl -s 'http://localhost:8080/api/products?keyword=耳机&sort=sales_desc'

# 加入购物车（替换 TOKEN 与 productId）
curl -s -X POST http://localhost:8080/api/cart/items \
  -H 'Content-Type: application/json' -H 'Authorization: Bearer TOKEN' \
  -d '{"productId":1,"quantity":2}'
```

## 数据库表

| 表 | 说明 |
| --- | --- |
| `users` | 用户：用户名唯一、PBKDF2 密码哈希、角色 USER/ADMIN |
| `category` | 分类：名称唯一、排序值 |
| `product` | 商品：分类、名称、副标题、描述、价格 DECIMAL(10,2)、库存、销量、封面（emoji 或图片 URL）、状态 ON_SALE/OFF_SALE |
| `cart_item` | 购物车项：`(user_id, product_id)` 唯一 |
| `address` | 收货地址：收货人、手机号、详细地址、是否默认 |
| `orders` | 订单：订单号唯一、状态、总额、收货信息快照、各阶段时间戳 |
| `order_item` | 订单明细：商品名称/图片/单价快照、数量、小计 |

## 关键设计

- **防超卖**：下单扣库存使用带条件的原子更新
  `update product set stock = stock - ? where id = ? and status = 'ON_SALE' and stock >= ?`，
  受影响行数为 0 即判定库存不足并回滚整个事务；多商品按下单 `productId` 升序处理，降低死锁概率。
- **订单状态机**：支付、取消、发货、确认收货均为「带前置状态条件」的 CAS 更新，
  并发重复操作只有一个能成功；取消订单只有在状态 CAS 成功后才归还库存，不会重复回补。
- **事务一致性**：创建订单（扣库存 → 写订单 → 写明细 → 清空购物车）在同一个 `@Transactional` 中，任一步失败整体回滚。
- **订单快照**：明细表保存下单时的商品名称、图片、单价，后续商品改价/改名/删除不影响历史订单。
- **金额**：统一使用 `BigDecimal` + `DECIMAL(10,2)`，避免浮点误差。
- **鉴权**：无状态 JWT + 拦截器；`@RequireLogin` / `@RequireAdmin` 注解声明式保护接口，用户之间订单、地址、购物车严格隔离。
- **统一异常**：`BizException(ErrorCode)` 携带业务码与 HTTP 状态，参数校验、重复键、非法 JSON、404 等均有统一 JSON 响应。
- **前端**：单页 hash 路由，原生 JS 渲染；商品封面字段兼容 emoji 与图片 URL（`imageUrl` 以 `http` 开头按图片展示，否则按 emoji 展示）。

## 测试

```bash
# 单元/集成测试（H2 内存库 MySQL 模式，不依赖本机 MySQL）
mvn test
```

- `MallIntegrationTest`（6 个用例）：完整下单到收货链路、取消回滚库存、越权与订单隔离、登录与参数校验、商品/分类管理生命周期、地址簿管理。
- `OversellConcurrencyTest`：库存 5 件、20 个并发下单请求，验证恰好成功 5 单、其余返回库存不足、库存最终为 0 且不为负。

对已启动的服务跑真实 MySQL 端到端冒烟（27 项检查）：

```bash
python scripts/smoke_test.py            # 默认 http://127.0.0.1:8080
```

## 简化说明与可扩展方向

本项目定位为「简单小型电商平台」，以下内容有意保持轻量：

- 支付为**模拟支付**，调用支付接口即视为成功，未接入真实支付渠道；
- 未实现待支付订单超时自动关闭（可用定时任务 + 取消逻辑扩展）；
- 未引入 Redis 缓存、消息队列、搜索中间件；
- 单模块工程，便于阅读与二次开发。
