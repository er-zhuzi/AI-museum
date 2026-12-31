# 听得见的博物馆

带 AI 讲解员的线上博物馆，互联网+课程设计项目。游客用手机浏览藏品、听讲解、向 AI 提问；管理员在电脑上维护藏品和宣传内容、查看数据。

<img src="D:\互联网+课程设计\游客端界面.png" alt="image-20270101005855700" style="zoom:50%;" align="left"/>

**游客端（手机页面）**

- 按展厅浏览和搜索藏品，微信扫一扫查看藏品
- 普通、少儿、英语三种讲解，支持语音朗读
- 向 AI 讲解员提问，回答逐段显示
- 评论、宣传内容、意见反馈
- 手机验证码登录、签到、邀请码和积分

<img src="D:\互联网+课程设计\管理端界面.png" alt="image-20270101010113632" align="left"/>

**管理端（电脑页面）**

- 数据板：点击量统计、展厅占比和趋势
- 藏品和宣传内容管理，AI 一键生成少儿和英语讲解
- 评论和反馈查看
- 博物馆钱包、消费记录、积分发放

## 技术栈

| 部分 | 技术 |
| --- | --- |
| 前端 | Vue 3、Vite、Vant、Element Plus、ECharts |
| 业务后端 | Java 21、Spring Boot 3.4.5、MyBatis-Plus、MySQL、Redis |
| AI 服务 | Python 3.13、FastAPI、DeepSeek、阿里云百炼语音合成 |

调用关系：前端 → Java（8080）→ Python（8001）→ DeepSeek、阿里云百炼。

## 目录

```
├── frontend/              前端
├── backend/
│   ├── java-service/      Java 后端
│   ├── ai-service/        Python AI 服务
│   └── 后端说明.md
├── tests/                 接口测试、AI 回答规则检查
└── 接口与数据库设计/      11 张表、47 个接口
```

## 快速开始

### 1. 准备环境

安装 JDK 21、Maven、MySQL、Redis、Node.js、Python 3.13 和 [uv](https://docs.astral.sh/uv/)，并设置环境变量：

| 环境变量 | 用途 | 是否必需 |
| --- | --- | --- |
| `MYSQL_PASSWORD` | MySQL 密码（用户名不是 root 时再设 `MYSQL_USERNAME`） | 是 |
| `DEEPSEEK_API_KEY` | AI 讲解员和讲解生成 | 是 |
| `DASHSCOPE_API_KEY` | 语音朗读 | 否 |
| `ALIBABA_CLOUD_ACCESS_KEY_ID`、`ALIBABA_CLOUD_ACCESS_KEY_SECRET` | 发送验证码短信，不设为演示模式 | 否 |
| `WECHAT_APP_ID`、`WECHAT_APP_SECRET` | 微信扫一扫 | 否 |

### 2. 启动

先启动 MySQL 和 Redis，然后在项目根目录分别打开三个终端。

AI 服务（Windows）：

```powershell
cd backend\ai-service
uv venv                                  # 仅首次
uv pip install -r requirements.txt       # 仅首次
.venv\Scripts\python.exe -m uvicorn app.main:app --port 8001
```

Java 后端：

```powershell
cd backend\java-service
mvn spring-boot:run
```

前端：

```powershell
cd frontend
npm install     # 仅首次
npm run dev
```

数据库 `museum`、数据表和演示数据会在首次启动时自动创建。

### 3. 访问

打开终端里显示的前端地址：

| 入口 | 地址 | 账号 |
| --- | --- | --- |
| 游客端 | `#/` | 任意手机号，演示模式下验证码为 `123456` |
| 管理端 | `#/admin` | `admin` / `123456` |

以上账号仅用于本地演示。部署到公网前，请修改管理员密码、设置 `JWT_SECRET`（32 位以上随机串）并开启短信验证。

## 文档

- [后端说明](backend/后端说明.md)：配置、部署、测试和排错
- [前端说明](frontend/前端说明.md)
- [接口与数据库设计](接口与数据库设计/接口与数据库设计.md)

## 图片来源

藏品图片来自维基共享资源，作者和授权协议见 [图片来源](frontend/图片来源.md)。
