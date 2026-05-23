<template>
  <div class="tank-card" :class="{ alerting: tank.alerting }">
    <el-card shadow="hover">
      <template #header>
        <div style="display:flex; align-items:center; justify-content:space-between;">
          <div>
            <strong>{{ tank.name || tank.code }}</strong>
            <span style="color:#909399; margin-left:8px; font-size:12px;">{{ tank.code }}</span>
          </div>
          <div>
            <el-tag v-if="tank.enhancedMonitoring" type="warning" effect="dark" style="margin-right:6px;">
              强化监控中
            </el-tag>
            <el-tag v-if="tank.alerting" type="danger" effect="dark">告警中</el-tag>
            <el-tag v-else-if="tank.online" type="success">在线</el-tag>
            <el-tag v-else type="info">离线</el-tag>
          </div>
        </div>
      </template>

      <el-row :gutter="16">
        <el-col :span="8">
          <div class="metric">
            <span class="label">pH 值</span>
            <span class="value" :class="{ warn: latest && latest.abnormal }">
              {{ latest ? fmt(latest.ph) : '--' }}
              <span class="unit"> ({{ tank.thresholds.phMin }}~{{ tank.thresholds.phMax }})</span>
            </span>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="metric">
            <span class="label">水温</span>
            <span class="value" :class="{ warn: latest && latest.abnormal }">
              {{ latest ? fmt(latest.temperature) : '--' }}
              <span class="unit"> ℃</span>
            </span>
            <span class="label">范围 {{ tank.thresholds.tempMin }}~{{ tank.thresholds.tempMax }} ℃</span>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="metric">
            <span class="label">亚硝酸盐</span>
            <span class="value" :class="{ warn: latest && latest.abnormal }">
              {{ latest ? fmt(latest.nitrite) : '--' }}
              <span class="unit"> mg/L</span>
            </span>
            <span class="label">上限 {{ tank.thresholds.nitriteMax }} mg/L</span>
          </div>
        </el-col>
      </el-row>

      <div style="margin-top:10px; color:#909399; font-size:12px;">
        最近上报: {{ latest ? latest.createdAt : '--' }}
        <span v-if="tank.enhancedMonitoring && tank.enhancedUntil">
          · 强化监控至 {{ tank.enhancedUntil }}
        </span>
      </div>

      <div style="margin-top:12px; display:flex; gap:8px;">
        <el-button
          type="primary"
          size="small"
          :loading="submitting"
          :disabled="tank.enhancedMonitoring"
          @click="onWaterChanged"
        >
          我已换水
        </el-button>
        <el-button size="small" @click="$emit('view-detail', tank)">
          详情
        </el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'

const props = defineProps({
  tank: { type: Object, required: true }
})

const emit = defineEmits(['water-changed', 'view-detail'])

const submitting = ref(false)
const latest = computed(() => props.tank.latest)

const fmt = (v) => {
  if (v === null || v === undefined) return '--'
  return Number(v).toFixed(2)
}

const onWaterChanged = async () => {
  submitting.value = true
  try {
    await emit('water-changed', props.tank)
  } catch (e) {
    ElMessage.error('换水确认失败，请重试')
  } finally {
    submitting.value = false
  }
}
</script>
