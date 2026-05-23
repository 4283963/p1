import json
import random
import signal
import sys
import threading
import time
from dataclasses import dataclass, field
from typing import Dict, List

import paho.mqtt.client as mqtt


BROKER = "localhost"
PORT = 1883
SENSOR_TOPIC = "aquarium/sensor/{tank}"
COMMAND_TOPIC = "aquarium/command/+"
COMMAND_TOPIC_FILTER = "aquarium/command/#"
USERNAME = ""
PASSWORD = ""

DEFAULT_INTERVAL = 5
ENHANCED_INTERVAL = 60
ENHANCED_DURATION = 3600


@dataclass
class TankProfile:
    code: str
    name: str
    ph_base: float
    temp_base: float
    nitrite_base: float
    abnormal_bias_rounds: int = 0
    interval: int = DEFAULT_INTERVAL
    restore_at: float = 0.0


TANKS: List[TankProfile] = [
    TankProfile("TANK-001", "客厅金鱼缸", 7.2, 25.0, 0.15),
    TankProfile("TANK-002", "书房龙鱼缸", 7.0, 28.0, 0.10),
    TankProfile("TANK-003", "阳台水草缸", 6.5, 24.0, 0.18),
    TankProfile("TANK-004", "儿童房热带鱼缸", 7.4, 26.5, 0.12),
]

_next_publish: Dict[str, float] = {}
_lock = threading.Lock()


def build_client() -> mqtt.Client:
    client = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2, client_id="aquarium-agent")
    if USERNAME:
        client.username_pw_set(USERNAME, PASSWORD)
    client.on_connect = on_connect
    client.on_disconnect = lambda c, u, flags, rc, props: print(f"[agent] MQTT 断开: {rc}")
    client.on_message = on_message
    return client


def on_connect(client, userdata, flags, rc, props):
    print(f"[agent] MQTT 连接结果: {rc}")
    client.subscribe(COMMAND_TOPIC_FILTER, qos=1)
    print(f"[agent] 已订阅命令主题: {COMMAND_TOPIC_FILTER}")


def on_message(client, userdata, msg):
    try:
        payload = json.loads(msg.payload.decode("utf-8"))
    except Exception:
        print(f"[agent] 命令消息解析失败: {msg.payload}")
        return
    action = payload.get("action")
    tank_code = payload.get("tank")
    if not action or not tank_code:
        return
    if action == "WATER_CHANGED":
        interval = int(payload.get("intervalSeconds", ENHANCED_INTERVAL))
        duration = int(payload.get("durationSeconds", ENHANCED_DURATION))
        apply_enhanced(tank_code, interval, duration)
    elif action == "RESTORE":
        interval = int(payload.get("intervalSeconds", DEFAULT_INTERVAL))
        apply_restore(tank_code, interval)
    print(f"[agent] 处理命令 topic={msg.topic} payload={payload}")


def apply_enhanced(tank_code: str, interval: int, duration: int) -> None:
    with _lock:
        for tank in TANKS:
            if tank.code == tank_code:
                tank.interval = interval
                tank.restore_at = time.time() + duration
                _next_publish[tank_code] = time.time()
                print(f"[agent] 鱼缸 {tank_code} 进入强化监控：间隔 {interval}s，持续 {duration}s")
                return


def apply_restore(tank_code: str, interval: int) -> None:
    with _lock:
        for tank in TANKS:
            if tank.code == tank_code:
                tank.interval = interval
                tank.restore_at = 0.0
                _next_publish[tank_code] = time.time()
                print(f"[agent] 鱼缸 {tank_code} 已恢复正常频率：间隔 {interval}s")
                return


def check_auto_restore() -> None:
    now = time.time()
    with _lock:
        for tank in TANKS:
            if tank.restore_at > 0 and now >= tank.restore_at:
                tank.interval = DEFAULT_INTERVAL
                tank.restore_at = 0.0
                print(f"[agent] 鱼缸 {tank.code} 强化监控到期，自动恢复 {DEFAULT_INTERVAL}s 间隔")


def jitter(base: float, scale: float) -> float:
    return round(base + random.uniform(-scale, scale), 3)


def publish_reading(client: mqtt.Client, tank: TankProfile) -> None:
    ph = jitter(tank.ph_base, 0.15)
    temperature = jitter(tank.temp_base, 0.6)
    nitrite = max(0.0, jitter(tank.nitrite_base, 0.08))

    if tank.abnormal_bias_rounds > 0:
        ph = round(ph - 0.8, 3)
        temperature = round(temperature + 3.5, 3)
        nitrite = round(nitrite + 0.6, 3)
        tank.abnormal_bias_rounds -= 1

    payload = {
        "tank": tank.code,
        "name": tank.name,
        "ph": ph,
        "temperature": temperature,
        "nitrite": nitrite,
        "timestamp": int(time.time() * 1000),
    }
    topic = SENSOR_TOPIC.format(tank=tank.code)
    client.publish(topic, json.dumps(payload), qos=1)
    print(f"[agent] {topic} -> {payload}")


def trigger_abnormal(tank_code: str, rounds: int = 3) -> None:
    for tank in TANKS:
        if tank.code == tank_code:
            tank.abnormal_bias_rounds = max(tank.abnormal_bias_rounds, rounds)
            print(f"[agent] 已注入 {rounds} 次异常偏置 -> {tank.code}")
            return


def run_console(client: mqtt.Client) -> None:
    def handler(signum, frame):
        print("\n[agent] 退出")
        client.loop_stop()
        client.disconnect()
        sys.exit(0)

    signal.signal(signal.SIGINT, handler)
    signal.signal(signal.SIGTERM, handler)

    now = time.time()
    for tank in TANKS:
        _next_publish[tank.code] = now

    try:
        while True:
            check_auto_restore()
            now = time.time()
            with _lock:
                for tank in TANKS:
                    next_time = _next_publish.get(tank.code, now)
                    if now >= next_time:
                        publish_reading(client, tank)
                        _next_publish[tank.code] = now + tank.interval
            time.sleep(1)
    except KeyboardInterrupt:
        print("\n[agent] 退出")
        client.loop_stop()
        client.disconnect()


def main() -> None:
    print("[agent] 目标鱼缸:", [t.code for t in TANKS])
    print("[agent] 手动触发异常示例:  python -c \"import agent; agent.trigger_abnormal('TANK-001', 4)\"")
    client = build_client()
    client.connect(BROKER, PORT, keepalive=60)
    client.loop_start()
    time.sleep(1)

    if len(sys.argv) > 1 and sys.argv[1] == "demo-abnormal":
        target = sys.argv[2] if len(sys.argv) > 2 else TANKS[0].code
        rounds = int(sys.argv[3]) if len(sys.argv) > 3 else 4
        trigger_abnormal(target, rounds)
        time.sleep(5 * (rounds + 2))
        client.loop_stop()
        client.disconnect()
        return

    run_console(client)


if __name__ == "__main__":
    main()
