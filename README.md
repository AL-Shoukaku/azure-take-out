# 碧蓝外卖(azure-take-out) —— 基于《苍穹外卖》二次开发的外卖演示平台

![Version](https://img.shields.io/badge/version-v1.3.0-blue)

## 📖 项目简介

本项目源自于黑马程序员的《苍穹外卖》教学项目。

原项目是一个业务闭环的外卖平台，能够实现**用户登录->加入购物车->下单->支付->商家接单->骑手配送->订单完成**的完整业务流程。

- [原始代码](https://github.com/smith-gala/2026-source-code)
- [b站课程视频](https://www.bilibili.com/video/BV1TP411v7v6/?spm_id_from=333.337.search-card.all.click)

本项目在原项目的基础上进行了整理、升级与二次开发。

## ✨ 项目亮点

- 修复了原项目中的若干 bug，如缺少事务注解，购物车与菜品/套餐信息不同步等
- 将原项目的 SpringBoot 从 2.7.3 升级到了 3.5.16，JDK 从 8 升级到了 21,相关依赖版本做了配套升级
- 将 JJWT,FastJson,POI,MD5 等过于老旧的组件或不安全的算法进行了升级或替换
- 将管理端前端升级为 Vue 3、Vite、Element Plus 和 Pinia，制作了新的 logo 和背景图
- 将用户端前端用 Vue3 重写为网页，解决原版必须注册微信小程序账号才能使用的痛点
- 将缓存操作进行了封装，使用 `KeyLock` 在单个后端实例内合并同一个 key 的缓存回填，用空值缓存和抖动 TTL 分别减少缓存穿透和缓存雪崩。
- 增加了优惠券功能，实现发券 -> 领券 -> 用券的完整闭环。使用 Redis Lua 原子预扣库存并校验购买资格，解决并发情境下的超卖以及一人一单问题。
- 使用 RabbitMQ 异步创建购券订单，生产者通过 publisher confirm/return 确认投递。消费端按订单号去重，失败时补偿库存与购买资格。建单和补偿按订单号共用 `KeyLock`，这部分互斥依赖两者运行在同一个后端实例。
- 支持 Docker Compose 一键启动管理端、用户端、后端、MySQL、Redis 和 RabbitMQ，首次启动时自动初始化空数据库。

## 🖼 图片展示

### 管理端工作台

![管理端工作台](assets/images/admin-display.webp)

### 用户端在线点餐

![用户端在线点餐](assets/images/user-display.webp)

## 🚀 功能介绍

项目包含管理端和用户端，覆盖店铺运营、在线点餐和订单处理等外卖平台功能。

### 管理端

- **登录与退出**：使用员工账号登录管理后台，支持退出登录。
- **员工管理**：编辑和查询员工信息；仅 `admin` 可新增、启用或禁用员工，且不能禁用自己。
- **分类管理**：管理菜品与套餐分类，支持新增、修改、删除、查询及启用、禁用。
- **菜品管理**：维护菜品名称、价格、图片和口味，支持新增、修改、查询、批量删除及起售、停售。
- **套餐管理**：组合菜品创建套餐，维护套餐信息，支持新增、修改、查询、删除及起售、停售。
- **优惠券管理**支持发布、编辑、查询和起售、停售代金券与满减券，也可查看购券订单并处理符合条件的退款。
- **店铺管理**：查看并设置店铺的营业、打烊状态。
- **订单管理**：按条件和状态查询订单、查看订单详情，执行接单、拒单、取消、派送和完成操作；系统自动取消超时未支付订单，并定时处理派送中的订单。
- **工作台**：查看今日营业额、有效订单数、订单完成率、平均客单价和新增用户，以及订单、菜品和套餐的状态概览。
- **数据统计与报表**：按日期范围统计营业额、用户数量、订单数量与完成率，查看销量前十的菜品，并导出运营数据 Excel 报表。
- **实时提醒**：接收新订单和客户催单消息，通过弹窗及语音提醒商家处理。

### 用户端

- **登录，注册与退出**：用户可以注册账号，使用账号密码登录，支持退出登录。
- **个人资料管理**：支持用户编辑头像，昵称，性别，手机号等个人资料，支持修改密码。
- **地址管理**：新增、修改、删除和查询收货地址，设置默认地址。
- **订单查询**：查看历史订单，按订单状态筛选，查看订单明细和处理状态。
- **订单操作**：取消尚未接单的订单、向商家催单，或通过“再来一单”将原订单商品加入购物车。
- **浏览商品**：查看店铺营业状态，按分类浏览菜品和套餐，查看价格、菜品口味及套餐包含的菜品。
- **购物车**：将菜品或套餐加入购物车，选择口味、调整数量，查看或清空购物车。
- **下单与支付**：选择收货地址、配送时间和餐具数量，填写订单备注，选择可用优惠券抵扣后提交订单并完成模拟支付。
- **抢优惠券**：可在优惠券页面免费领取满减券、购买代金券，并查看持有的券和购券订单。

## 🛠 技术栈

| 模块 | 技术 |
| --- | --- |
| 后端 | JDK21、Spring Boot 3.5.16、MyBatis、Druid、Redis、RabbitMQ、WebSocket、JWT、POI、Knife4j |
| 前端 | Vue 3 + TypeScript + Vite + Element Plus + Pinia |
| 数据库 | MySQL 8.4，用于持久化数据|
| 缓存 | Redis 8.2，用于缓存菜品、优惠券及预扣记录等信息|
| 消息队列 | RabbitMQ 4.4，用于异步购券建单 |

## ⚡ 快速开始

支持本地运行和 Docker 启动两种方式。**以下命令均从仓库根目录执行**。

### 方式一：本地运行

#### 1. 准备环境

安装 JDK、Maven 和 Node.js 环境，启动 MySQL 、Redis 和 RabbitMQ。详细版本信息见下表：

| 环境/工具 | 版本或说明 |
| --- | --- |
| JDK | 21 |
| Maven | 3.9 |
| Node.js | 24.15.0+ |
| MySQL | 8.4 |
| Redis | 8.2 |
| RabbitMQ | 4.4 |

#### 2. 初始化数据库

首次运行时导入 [db/azure.sql](db/azure.sql)。**脚本会删除并重建 `azure_take_out` 库中的同名表，已有数据请勿重复导入。**

```bash
mysql -u root -p < db/azure.sql
```

初始演示图片位于 [`assets/initImage`](assets/initImage/)

#### 3. 启动后端

首次配置时，将 [application-local.example.yml](azure-take-out/azure-server/src/main/resources/application-local.example.yml) 复制为同目录下的 `application-local.yml`。核对 MySQL、Redis 和 RabbitMQ 的连接信息，执行两次 `openssl rand -base64 32`，将结果分别填入两个 JWT 密钥字段。

| 配置项 | 说明 |
| --- | --- |
| `azure.datasource.host / port / database / username / password` | 本机 MySQL 地址、端口、库名（默认 `azure_take_out`）、用户名和密码 |
| `azure.redis.host / port / database` | Redis 地址、端口和库编号（默认 `0`） |
| `azure.rabbitmq.host / port / username / password` | RabbitMQ 地址、端口及连接账号 |
| `azure.upload-path` | 上传图片的保存目录|
| `azure.jwt` | 服务器密钥，可以用 `openssl rand -base64 32` 生成 |

在 IDEA 中打开 `azure-take-out` 目录，等待 Maven 依赖加载完成后运行 [AzureApplication](azure-take-out/azure-server/src/main/java/com/azure/AzureApplication.java)。


#### 4. 启动前端

打开两个终端，分别运行以下命令。首次运行或依赖变化时执行 `npm ci`。

```bash
# 终端一，管理端
cd admin-frontend
npm ci
npm run dev
```

```bash
# 终端二，用户端
cd user-frontend
npm ci
npm run dev
```

#### 5. 访问地址与默认账号

访问管理端：http://localhost:5173
访问用户端：http://localhost:5174
访问后端接口文档：http://localhost:8080/doc.html

默认账号：
| 端 | 账号 | 密码 |
| --- | --- | --- |
| 管理端 | `admin` | `123456` |
| 用户端 | `demo01` | `123456` |

### 方式二：Docker 启动

安装 Docker 和 Docker Compose。首次运行时，将 [.env.example](.env.example) 复制为根目录下的 `.env.local`，按文件注释填写密码和密钥。已有配置请保留。

Compose 会启动前后端、MySQL、Redis 和 RabbitMQ，首次启动时自动初始化数据库。如果当前用户没有 Docker 权限，请在命令前加 `sudo`。

第一次构建与启动：

```bash
# 构建并启动项目，代码未变时可省略 --build
docker compose --env-file .env.local up -d --build --wait
```

后续的停止与启动：

```bash
# 停止项目，保留数据
docker compose --env-file .env.local stop
# 启动项目
docker compose --env-file .env.local start
```

访问管理端：http://localhost:5173
访问用户端：http://localhost:5174
访问后端接口文档：http://localhost:8080/doc.html

默认账号：
| 端 | 账号 | 密码 |
| --- | --- | --- |
| 管理端 | `admin` | `123456` |
| 用户端 | `demo01` | `123456` |

## 📂 项目结构

以下展示主要源码、资源与测试目录。

```text
azure-take-out/
├── assets/
│   ├── images/                                # README 中的管理端与用户端演示截图
│   └── initImage/                             # 随后端构建打包的菜品与套餐图片
├── azure-take-out/                            # 后端（Maven 多模块）
├── admin-frontend/                            # 管理端前端(Vue3)
├── user-frontend/                             # 用户端前端(Vue3)
├── db/
│   ├── azure.sql                              # 建库建表与初始数据，默认密码使用 Argon2id 哈希
│   └── 数据库设计文档.md
├── docker-compose.yaml                        # Docker Compose 配置文件
├── .gitignore                                 # 构建产物、本地配置等忽略规则
├── CHANGELOG.md                               # 版本更新日志
└── README.md                                  # 项目说明与运行指南
```

模块文档：

- [后端 README](azure-take-out/README.md)：主要技术栈、模块划分与目录职责。
- [管理端前端 README](admin-frontend/README.md)：主要技术栈、目录结构及运行、测试与部署说明。
- [用户端前端 README](user-frontend/README.md)：主要技术栈、目录结构及运行、测试与部署说明。

## 🗄 数据库设计

见 `db/数据库设计文档.md`。
