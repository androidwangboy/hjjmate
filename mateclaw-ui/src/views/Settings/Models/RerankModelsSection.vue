<template>
  <!-- 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：新增 Rerank 重排序模型独立配置区块，支持添加、测试、系统默认与删除；代码来源：AI生成 -->
  <div class="provider-group rerank-section">
    <h3 class="group-title">
      <svg class="group-title__icon" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
        <path d="M3 6h18M3 12h14M3 18h9" />
        <path d="M17 16l3 3 3-3M20 10v9" transform="translate(-3 0)" />
      </svg>
      {{ t('settings.model.rerank.title') }}
      <span class="group-hint">{{ t('settings.model.rerank.hint') }}</span>
    </h3>

    <div v-if="loading" class="loading-state">{{ t('settings.model.rerank.loading') }}</div>

    <template v-else>
      <div v-if="models.length === 0" class="empty-state">
        {{ t('settings.model.rerank.empty') }}
      </div>

      <div v-else class="rerank-grid">
        <div v-for="model in models" :key="model.id" class="rerank-card">
          <div class="rerank-card-header">
            <div class="rerank-name">
              {{ model.name }}
              <span v-if="String(model.id) === defaultModelId" class="default-badge">
                {{ t('settings.model.rerank.defaultBadge') }}
              </span>
            </div>
            <span class="provider-badge">{{ model.provider }}</span>
          </div>
          <div class="rerank-model-id">{{ model.modelName }}</div>

          <div
            v-if="testResults[String(model.id)]"
            class="test-result"
            :class="testResults[String(model.id)].success ? 'success' : 'error'"
          >
            <span v-if="testResults[String(model.id)].success">
              ✓ {{ t('settings.model.rerank.testPassed', { score: formatScore(testResults[String(model.id)].score) }) }}
            </span>
            <span v-else>✗ {{ testResults[String(model.id)].message }}</span>
          </div>

          <div class="rerank-actions">
            <button
              class="card-btn test-btn"
              :disabled="testingId === String(model.id)"
              @click="onTest(model)"
            >
              {{ testingId === String(model.id) ? t('settings.model.rerank.testing') : t('settings.model.rerank.test') }}
            </button>
            <button
              v-if="String(model.id) !== defaultModelId"
              class="card-btn"
              @click="onSetDefault(model)"
            >
              {{ t('settings.model.rerank.setDefault') }}
            </button>
            <button
              v-else
              class="card-btn"
              @click="onClearDefault"
            >
              {{ t('settings.model.rerank.clearDefault') }}
            </button>
            <button
              v-if="!model.builtin"
              class="card-btn danger"
              @click="onDelete(model)"
            >
              {{ t('settings.model.rerank.delete') }}
            </button>
          </div>
        </div>
      </div>

      <div class="rerank-add-box">
        <div class="add-box-title">{{ t('settings.model.rerank.addTitle') }}</div>
        <div class="add-box-hint">{{ t('settings.model.rerank.addHint') }}</div>

        <div v-if="providers.length === 0" class="no-providers">
          {{ t('settings.model.rerank.noProviders') }}
        </div>

        <template v-else>
          <div class="form-grid">
            <div class="form-group">
              <label class="form-label">{{ t('settings.model.rerank.provider') }}</label>
              <select v-model="form.providerId" class="form-input">
                <option value="" disabled>{{ t('settings.model.rerank.selectProvider') }}</option>
                <option v-for="p in providers" :key="p.id" :value="p.id">{{ p.name }}</option>
              </select>
            </div>
            <div class="form-group">
              <label class="form-label">{{ t('settings.model.rerank.modelName') }}</label>
              <input
                v-model.trim="form.modelName"
                class="form-input"
                :placeholder="t('settings.model.rerank.modelNamePlaceholder')"
              />
            </div>
            <div class="form-group">
              <label class="form-label">{{ t('settings.model.rerank.displayName') }}</label>
              <input
                v-model.trim="form.displayName"
                class="form-input"
                :placeholder="t('settings.model.rerank.displayNamePlaceholder')"
              />
            </div>
          </div>
          <div class="add-actions">
            <button
              class="btn-primary"
              :disabled="adding || !form.providerId || !form.modelName"
              @click="onAdd"
            >
              {{ adding ? t('settings.model.rerank.adding') : t('settings.model.rerank.add') }}
            </button>
          </div>
        </template>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { modelApi } from '@/api'
import { mcToast } from '@/composables/useMcToast'
import { mcConfirm } from '@/components/common/useConfirm'

interface RerankModel {
  id: string | number
  name: string
  provider: string
  modelName: string
  enabled?: boolean
  builtin?: boolean
}

interface ProviderOption {
  id: string
  name: string
}

const { t } = useI18n()

const models = ref<RerankModel[]>([])
const providers = ref<ProviderOption[]>([])
const loading = ref(false)
const defaultModelId = ref<string>('')
const testingId = ref<string>('')
const adding = ref(false)
const testResults = ref<Record<string, { success: boolean; score?: number; message?: string }>>({})

const form = reactive({
  providerId: '',
  modelName: '',
  displayName: '',
})

function formatScore(score?: number): string {
  return typeof score === 'number' && Number.isFinite(score) ? score.toFixed(4) : '-'
}

async function loadAll() {
  loading.value = true
  try {
    const [listRes, defaultRes, providerRes] = await Promise.all([
      modelApi.listByType('rerank'),
      modelApi.getDefaultRerank(),
      modelApi.listProviders(),
    ])
    models.value = (listRes.data as RerankModel[]) || []
    defaultModelId.value = String((defaultRes.data as any)?.defaultModelId || '')
    providers.value = ((providerRes.data as any[]) || []).map(p => ({ id: p.id, name: p.name }))
  } catch (e: any) {
    console.error('[RerankModels] Load failed:', e?.message)
  } finally {
    loading.value = false
  }
}

async function onTest(model: RerankModel) {
  testingId.value = String(model.id)
  try {
    const res = await modelApi.testRerank(model.id)
    const data = res.data as any
    testResults.value[String(model.id)] = {
      success: !!data?.success,
      score: data?.topScore,
      message: data?.message,
    }
  } catch (e: any) {
    testResults.value[String(model.id)] = {
      success: false,
      message: e?.message || t('settings.model.rerank.addFailed'),
    }
  } finally {
    testingId.value = ''
  }
}

async function onSetDefault(model: RerankModel) {
  try {
    await modelApi.setDefaultRerank(model.id)
    defaultModelId.value = String(model.id)
  } catch (e: any) {
    mcToast.error(e?.message || t('settings.model.rerank.addFailed'))
  }
}

async function onClearDefault() {
  try {
    await modelApi.setDefaultRerank('')
    defaultModelId.value = ''
  } catch (e: any) {
    mcToast.error(e?.message || t('settings.model.rerank.addFailed'))
  }
}

async function onAdd() {
  const modelName = form.modelName.trim()
  if (!form.providerId || !modelName) {
    mcToast.error(t('settings.model.rerank.nameRequired'))
    return
  }
  adding.value = true
  try {
    await modelApi.create({
      name: form.displayName.trim() || modelName,
      provider: form.providerId,
      modelName,
      modelType: 'rerank',
      description: '',
      builtin: false,
      isDefault: false,
      enabled: true,
    } as any)
    form.modelName = ''
    form.displayName = ''
    mcToast.success(t('settings.model.rerank.added'))
    await loadAll()
  } catch (e: any) {
    mcToast.error(e?.message || t('settings.model.rerank.addFailed'))
  } finally {
    adding.value = false
  }
}

async function onDelete(model: RerankModel) {
  const ok = await mcConfirm({
    title: t('common.confirm'),
    message: t('settings.model.rerank.deleteConfirm', { name: model.name }),
    confirmText: t('settings.model.rerank.delete'),
    tone: 'danger',
  })
  if (!ok) return
  try {
    await modelApi.delete(model.id)
    if (String(model.id) === defaultModelId.value) {
      await modelApi.setDefaultRerank('')
    }
    mcToast.success(t('settings.model.rerank.deleted'))
    await loadAll()
  } catch (e: any) {
    mcToast.error(e?.message || t('settings.model.rerank.deleteFailed'))
  }
}

onMounted(loadAll)
defineExpose({ refresh: loadAll })
</script>

<style scoped>
.rerank-section {
  margin-top: 24px;
}
.group-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 14px;
  font-size: 16px;
  font-weight: 600;
  color: var(--mc-text-primary);
}
.group-title__icon {
  flex-shrink: 0;
  color: var(--mc-text-secondary);
}
.group-hint {
  font-size: 12px;
  font-weight: 400;
  color: var(--mc-text-tertiary);
  margin-left: 4px;
}
.loading-state, .empty-state {
  padding: 32px;
  text-align: center;
  color: var(--mc-text-tertiary);
  background: var(--mc-bg-sunken);
  border-radius: 8px;
}

.rerank-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 12px;
}
.rerank-card {
  padding: 16px;
  background: var(--mc-bg-surface);
  border: 1px solid var(--mc-border);
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.rerank-card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.rerank-name {
  font-weight: 600;
  font-size: 14px;
  color: var(--mc-text-primary);
  display: flex;
  align-items: center;
  gap: 6px;
}
.default-badge {
  font-size: 10px;
  padding: 2px 6px;
  background: var(--mc-primary-bg);
  color: var(--mc-primary);
  border-radius: 4px;
  font-weight: 600;
}
.provider-badge {
  font-size: 11px;
  padding: 2px 8px;
  background: var(--mc-bg-sunken);
  color: var(--mc-text-secondary);
  border-radius: 999px;
}
.rerank-model-id {
  font-size: 12px;
  font-family: 'JetBrains Mono', 'Fira Code', 'Consolas', monospace;
  color: var(--mc-text-tertiary);
}
.test-result {
  font-size: 12px;
  padding: 6px 8px;
  border-radius: 4px;
}
.test-result.success {
  background: rgba(34, 197, 94, 0.1);
  color: rgb(21, 128, 61);
}
.test-result.error {
  background: var(--mc-danger-bg);
  color: var(--mc-danger);
}
.rerank-actions {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}
.card-btn {
  flex: 1;
  padding: 6px 12px;
  font-size: 12px;
  border-radius: 4px;
  border: 1px solid var(--mc-border);
  background: transparent;
  color: var(--mc-text-primary);
  cursor: pointer;
}
.card-btn:hover:not(:disabled) { background: var(--mc-bg-sunken); }
.card-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.test-btn {
  background: var(--mc-primary-bg);
  color: var(--mc-primary);
  border-color: var(--mc-primary);
}
.card-btn.danger {
  background: var(--mc-danger-bg);
  color: var(--mc-danger);
  border-color: var(--mc-danger);
}

.rerank-add-box {
  margin-top: 16px;
  padding: 16px;
  border: 1px dashed var(--mc-border);
  border-radius: 8px;
  background: var(--mc-bg-sunken);
}
.add-box-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--mc-text-primary);
}
.add-box-hint {
  margin-top: 4px;
  font-size: 12px;
  color: var(--mc-text-tertiary);
}
.no-providers {
  margin-top: 12px;
  font-size: 13px;
  color: var(--mc-text-secondary);
}
.form-grid {
  margin-top: 12px;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 12px;
}
.form-label {
  display: block;
  font-size: 13px;
  color: var(--mc-text-secondary);
  margin-bottom: 6px;
}
.form-input {
  width: 100%;
  border: 1px solid var(--mc-border);
  border-radius: 8px;
  padding: 9px 12px;
  font-size: 14px;
  background: var(--mc-bg-surface);
  color: var(--mc-text-primary);
}
.form-input:focus {
  outline: none;
  border-color: var(--mc-primary);
  box-shadow: 0 0 0 2px rgba(217, 119, 87, 0.1);
}
.add-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
.btn-primary {
  border: none;
  border-radius: 8px;
  padding: 9px 16px;
  font-size: 14px;
  cursor: pointer;
  background: var(--mc-primary);
  color: white;
}
.btn-primary:hover:not(:disabled) { background: var(--mc-primary-hover); }
.btn-primary:disabled { opacity: 0.5; cursor: not-allowed; }
</style>
