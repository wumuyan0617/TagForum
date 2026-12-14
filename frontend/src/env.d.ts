/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** 是否启用内置 Mock：默认启用，设为 "false" 时请求真实后端 */
  readonly VITE_USE_MOCK?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
