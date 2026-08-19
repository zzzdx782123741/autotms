export type BrowserMode = 'ON_DEMAND' | 'ALWAYS_ON'
export type BrowserStatus = 'LOGGED_OUT' | 'STARTING' | 'AWAITING_LOGIN' | 'KEEP_ALIVE' | 'HIBERNATED' | 'COLLECTING' | 'ALWAYS_ON' | 'REAUTH_REQUIRED' | 'FAILED'

export interface ExternalSystem {
  id: number
  name: string
  loginUrl: string
  waybillUrl?: string
  browserMode: BrowserMode
  status: BrowserStatus
  alwaysOnSuggested: boolean
  nextRunAt?: string
  lastRunAt?: string
  lastRunStatus?: string
}

export type ScheduleFrequency = 'DAILY' | 'INTERVAL'
export interface CollectionConfig { enabled: boolean; frequency: ScheduleFrequency; dailyTime?: string; intervalHours?: number; timezone: string; nextRunAt?: string; lastRunAt?: string; lastRunStatus?: string }
export interface MappingRule { sourceField: string; targetField: string; transform: 'DIRECT' | 'REGEX_EXTRACT' | 'ENUM_MAP' | 'DATETIME_PARSE' | 'NUMBER_CLEAN'; expression?: string; groupIndex?: number; enumValues?: Record<string, string> }
export interface SetupStep { code: 'LOGIN' | 'SOURCE_PAGE' | 'SOURCE_SCHEMA' | 'MAPPING' | 'TRIAL_RUN'; name: string; status: 'COMPLETE' | 'CURRENT' | 'LOCKED' | 'ERROR'; message?: string }
export interface SetupStatus { completed: boolean; successfulTrial: boolean; scheduleEnabled: boolean; sourceSchemaFingerprint?: string; mappingVersion: number; steps: SetupStep[] }
export interface SourceField { name: string; type: 'STRING' | 'NUMBER' | 'DATETIME'; derived: boolean }
export interface SourceSchemaSnapshot { fingerprint: string; sourceUrl: string; detectedAt: string; fields: SourceField[] }
export interface StandardField { code: string; name: string; type: string; required: boolean; description: string; allowedTransforms: MappingRule['transform'][] }

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    ...init,
    headers: { 'Content-Type': 'application/json', ...(init?.headers || {}) },
  })
  const body = await response.json().catch(() => ({}))
  if (!response.ok) throw new Error(body.error || `请求失败（${response.status}）`)
  return body as T
}

export const api = {
  login: (username: string, password: string) => request<{ username: string }>('/api/auth/login', {
    method: 'POST', body: JSON.stringify({ username, password }),
  }),
  me: () => request<{ username: string }>('/api/auth/me'),
  logout: () => request<{ ok: boolean }>('/api/auth/logout', { method: 'POST' }),
  systems: () => request<ExternalSystem[]>('/api/external-systems'),
  createSystem: (payload: Omit<ExternalSystem, 'id' | 'status' | 'alwaysOnSuggested'>) =>
    request<ExternalSystem>('/api/external-systems', { method: 'POST', body: JSON.stringify(payload) }),
  updateWaybillUrl: (id: number, waybillUrl: string) => request<ExternalSystem>(`/api/external-systems/${id}/waybill-url`, {
    method: 'PATCH', body: JSON.stringify({ waybillUrl }),
  }),
  startBrowser: (id: number) => request<{ id: string; remoteUrl: string; status: BrowserStatus }>(`/api/external-systems/${id}/browser-sessions`, { method: 'POST' }),
  completeLogin: (sessionId: string) => request<{ currentUrl?: string }>(`/api/browser-sessions/${sessionId}/complete-login`, { method: 'POST' }),
  captureCurrentPage: (sessionId: string) => request<{ systemId: number; currentUrl: string }>(`/api/browser-sessions/${sessionId}/capture-current-page`, { method: 'POST' }),
  probe: (id: number) => request<{ columns: string[]; sampleRows: Record<string, string>[] }>(`/api/external-systems/${id}/probe`, { method: 'POST' }),
  setupStatus: (id: number) => request<SetupStatus>(`/api/external-systems/${id}/setup-status`),
  sourceSchema: (id: number) => request<SourceSchemaSnapshot>(`/api/external-systems/${id}/source-schema`),
  detectSourceSchema: (id: number) => request<{ snapshot: SourceSchemaSnapshot; sampleRows: Record<string, unknown>[]; recommendedRules: MappingRule[] }>(`/api/external-systems/${id}/source-schema-detections`, { method: 'POST' }),
  mappingMetadata: () => request<{ standardFields: StandardField[]; transforms: { code: MappingRule['transform']; name: string; parameterHint?: string }[] }>('/api/mapping-metadata'),
  collect: (id: number) => request<{ status: string; collectedCount: number; successCount: number; exceptionCount: number }>(`/api/external-systems/${id}/collection-runs`, { method: 'POST' }),
  collectionConfig: (id: number) => request<CollectionConfig>(`/api/external-systems/${id}/collection-config`),
  updateCollectionConfig: (id: number, payload: Partial<CollectionConfig>) => request<CollectionConfig>(`/api/external-systems/${id}/collection-config`, { method: 'PATCH', body: JSON.stringify(payload) }),
  mappings: (id: number) => request<{ version: number; active: boolean; sourceSchemaFingerprint?: string; rules: MappingRule[] }>(`/api/external-systems/${id}/mappings`),
  saveMappings: (id: number, sourceSchemaFingerprint: string, rules: MappingRule[]) => request<{ version: number; active: boolean; sourceSchemaFingerprint: string; rules: MappingRule[] }>(`/api/external-systems/${id}/mappings`, { method: 'PUT', body: JSON.stringify({ sourceSchemaFingerprint, rules }) }),
  mappingPreview: (id: number, rules: MappingRule[]) => request<{ validation: { valid: boolean; errors: string[] }; samples: { raw: Record<string, unknown>; canonical?: Record<string, unknown>; error?: string; ruleResults: { sourceField: string; targetField: string; input?: unknown; output?: unknown; error?: string }[] }[] }>(`/api/external-systems/${id}/mapping-preview`, { method: 'POST', body: JSON.stringify({ rules }) }),
  collectionRuns: () => request<any[]>('/api/collection-runs'),
  waybills: () => request<any[]>('/api/waybills'),
  pushWaybill: (id: number) => request<any>(`/api/waybills/${id}/push`, { method: 'POST' }),
  push: () => request<{ successCount: number; failedCount: number }>('/api/waybills/push', { method: 'POST' }),
  received: () => request<any[]>('/api/mock-tms/received'),
  exceptions: () => request<any[]>('/api/exceptions'),
  updateException: (id: number, draft: Record<string, unknown>) => request<any>(`/api/exceptions/${id}`, { method: 'PATCH', body: JSON.stringify(draft) }),
  resolveException: (id: number) => request<any>(`/api/exceptions/${id}/resolve`, { method: 'POST' }),
}
