import { nextTick } from 'vue'
import { ElNotification, ElMessageBox } from 'element-plus'

const queue = []
let showing = false
const seen = new Set()

function next() {
  if (showing) return
  const alert = queue.shift()
  if (!alert) return
  showing = true
  nextTick(() => {
    try {
      ElNotification({
        title: `鱼缸告警 · ${alert.tankName || alert.tankCode}`,
        message: `${alert.reason}｜${alert.detail}`,
        type: 'warning',
        duration: 6000
      })
    } catch (e) {
      console.warn('ElNotification 初始化失败，已跳过', e)
    }
    ElMessageBox.alert(
      `${alert.tankName || alert.tankCode} 水质异常：${alert.reason}。详细数据：${alert.detail}`,
      `告警 · ${alert.tankName || alert.tankCode}`,
      {
        type: 'warning',
        confirmButtonText: '我知道了',
        customClass: 'aquarium-alert-modal',
        closeOnClickModal: false,
        closeOnPressEscape: true
      }
    )
      .catch(() => {})
      .finally(() => {
        showing = false
        next()
      })
  })
}

export function enqueueAlert(alert) {
  if (!alert) return
  if (seen.has(alert.alertId)) return
  seen.add(alert.alertId)
  queue.push(alert)
  next()
}

export function resetAlertService() {
  queue.length = 0
  seen.clear()
  showing = false
}
