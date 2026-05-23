<template>
  <div class="app-main">
    <el-row :gutter="16" :justify="'space-between'" style="margin-bottom:16px;">
      <el-col :span="12">
        <h2 style="margin:0;">鱼缸状态总览</h2>
        <div style="color:#606266; margin-top:4px;">
          共 {{ tanks.length }} 个鱼缸 ·
          <span style="color:#67c23a;">在线 {{ onlineCount }}</span> ·
          <span style="color:#f56c6c;">告警 {{ alertCount }}</span>
          <span v-if="enhancedCount > 0" style="color:#e6a23c; margin-left:8px;">
            强化监控 {{ enhancedCount }}
          </span>
          <span v-if="!streamOpen" style="margin-left:12px; color:#e6a23c;">告警推送未连接</span>
          <span v-else style="margin-left:12px; color:#67c23a;">实时告警推送已连接</span>
        </div>
      </el-col>
      <el-col :span="12" style="text-align:right;">
        <el-button type="primary" @click="refresh">刷新</el-button>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col v-for="tank in tanks" :key="tank.id" :xs="24" :sm="12" :md="8" :lg="6">
        <TankCard
          :tank="tank"
          @water-changed="handleWaterChanged"
          @view-detail="handleViewDetail"
        />
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, ref, computed, nextTick } from 'vue'
import { ElMessage, ElNotification, ElMessageBox } from 'element-plus'
import TankCard from './components/TankCard.vue'
import { fetchTanks, waterChanged as waterChangedApi } from './api'
import { connectAlertStream } from './sse'
import { enqueueAlert, resetAlertService } from './alertService'

const tanks = ref([])
const streamOpen = ref(false)
let pollTimer = null
let es = null
let mounted = false

const onlineCount = computed(() => tanks.value.filter(t => t.online).length)
const alertCount = computed(() => tanks.value.filter(t => t.alerting).length)
const enhancedCount = computed(() => tanks.value.filter(t => t.enhancedMonitoring).length)

const refresh = async () => {
  try {
    tanks.value = await fetchTanks()
  } catch (e) {
    console.error('加载鱼缸列表失败', e)
  }
}

const markTankAlerting = (tankId) => {
  if (!Array.isArray(tanks.value)) return
  const idx = tanks.value.findIndex(t => t.id === tankId)
  if (idx !== -1) {
    tanks.value[idx] = { ...tanks.value[idx], alerting: true }
  }
}

const handleWaterChanged = async (tank) => {
  try {
    const res = await waterChangedApi(tank.id)
    ElMessage.success(`已确认「${tank.name || tank.code}」换水，进入 1 小时强化监控`)
    const idx = tanks.value.findIndex(t => t.id === tank.id)
    if (idx !== -1) {
      tanks.value[idx] = {
        ...tanks.value[idx],
        enhancedMonitoring: true,
        enhancedUntil: res.enhancedUntil,
        waterChangedAt: new Date().toISOString(),
        alerting: false
      }
    }
  } catch (e) {
    ElMessage.error('换水确认失败')
    throw e
  }
}

const handleViewDetail = (tank) => {
  const latest = tank.latest
  const detail = latest
    ? `pH=${latest.ph ?? '--'} / 水温=${latest.temperature ?? '--'}℃ / 亚硝酸盐=${latest.nitrite ?? '--'}mg/L`
    : '暂无数据'
  ElMessageBox.alert(
    `鱼缸：${tank.name || tank.code}\n编号：${tank.code}\n状态：${tank.alerting ? '告警中' : tank.online ? '在线' : '离线'}\n${tank.enhancedMonitoring ? '强化监控中，至 ' + tank.enhancedUntil + '\n' : ''}\n最新读数：${detail}`,
    '鱼缸详情',
    { confirmButtonText: '关闭', closeOnClickModal: true }
  ).catch(() => {})
}

onMounted(async () => {
  mounted = true
  await refresh()

  es = connectAlertStream(
    (alert) => {
      markTankAlerting(alert.tankId)
      if (!mounted) {
        nextTick(() => enqueueAlert(alert))
      } else {
        enqueueAlert(alert)
      }
    },
    () => { streamOpen.value = true },
    (e, stage) => {
      if (stage === 'closed') streamOpen.value = false
    }
  )

  pollTimer = setInterval(refresh, 5000)
})

onBeforeUnmount(() => {
  mounted = false
  pollTimer && clearInterval(pollTimer)
  pollTimer = null
  es && es.close()
  es = null
  resetAlertService()
})
</script>
