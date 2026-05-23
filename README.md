# 鱼缸水质联动监控系统

一个由三个模块组成的家用鱼缸水质实时监控系统：

- **aquarium-core** — Spring Boot 后端，对接 MySQL 存储数据，订阅 MQTT 传感器上报，提供 REST 与 SSE 实时推送。
- **aquarium-agent** — Python 轻量模拟采集端，定时通过 MQTT 向服务端发送各鱼缸的 pH / 水温 / 亚硝酸盐数据。
- **aquarium-ui** — Vue3 前端管理后台，实时列表展示所有鱼缸状态，异常告警通过 SSE 推送并弹窗。

## 系统架构

```
+----------------+   MQTT    +------------------+   REST/SSE   +----------------+
| aquarium-agent | --------> |  aquarium-core   | <----------> |  aquarium-ui   |
|  (Python)      |  topic:   |  (Spring Boot)   |              |  (Vue3)        |
|                | aquarium  |  + MySQL         |              |                |
+----------------+  /sensor/ +------------------+              +----------------+
```

## 告警逻辑

后端每次收到传感器数据时：

1. 按鱼缸阈值判断该条数据是否异常（pH、水温、亚硝酸盐任一越界即异常）。
2. 取该鱼缸最近 3 条读数，若全部异常且当前尚未告警，则：
   - 记录 `AlertEvent`；
   - 标记鱼缸 `alerting=true`；
   - 通过 SSE 向所有前端连接推送 `alert` 事件。
3. 若最近 3 条不再全部异常，则自动解除告警。

前端收到推送后会立即弹出模态框 + 顶部通知，并高亮对应鱼缸卡片。

## 模块说明

### aquarium-core

**运行**：

```bash
cd aquarium-core
# 需要先准备 MySQL & MQTT Broker（如 EMQX / Mosquitto）
# 默认连接:
#   MySQL : localhost:3306/aquarium  user=root password=root
#   MQTT  : tcp://localhost:1883
mvn spring-boot:run
```

**REST 接口**

| 方法 | 路径 | 说明 |
| ---- | ---- | ---- |
| GET  | `/api/tanks` | 鱼缸列表（含最新读数） |
| GET  | `/api/tanks/{id}` | 鱼缸详情 |
| PUT  | `/api/tanks/{id}` | 修改鱼缸名称与阈值 |
| GET  | `/api/tanks/{id}/readings?limit=50` | 历史读数 |
| GET  | `/api/alerts` | 未处理告警列表 |
| POST | `/api/alerts/{id}/resolve` | 处理告警 |
| GET  | `/stream/alerts` | SSE 实时告警流（事件名 `alert`） |

### aquarium-agent

```bash
cd aquarium-agent
pip install -r requirements.txt
python agent.py                 # 持续上报各鱼缸正常数据
python agent.py demo-abnormal   # 给默认鱼缸注入 4 次异常数据，触发后端告警
```

也可以在运行中通过 Python API 主动触发：

```python
import agent
agent.trigger_abnormal("TANK-002", 4)
```

### aquarium-ui

```bash
cd aquarium-ui
npm install
npm run dev
# 访问 http://localhost:5173
```

前端默认通过 Vite 代理将 `/api` 和 `/stream` 转发到 `http://localhost:8080`。

## 数据结构（MySQL）

- `tank` — 鱼缸基础信息与阈值
- `sensor_reading` — 每条传感器读数（带异常标记）
- `alert_event` — 告警事件（支持处理状态）

启动时若 `tank` 表为空，会自动写入 4 个示例鱼缸。
