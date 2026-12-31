// 调用后端接口。开发时 /api、/images、/uploads 由 Vite 转给 Java 后端（见 vite.config.js）
import { logoutAdmin, logoutVisitor, store } from './store'

const OFFLINE = '无法连接服务器，请确认后端已启动'

export class ApiError extends Error {
  constructor(message, code, status) {
    super(message)
    this.code = code
    this.status = status
  }
}

const sessions = {
  visitor: { token: () => store.token, logout: () => logoutVisitor() },
  admin: { token: () => store.adminToken, logout: () => logoutAdmin() },
}

// as 指定带哪个身份的令牌（'visitor' 或 'admin'），不指定就不带。返回原始响应，出错时抛 ApiError
export async function apiFetch(path, { as, method = 'GET', query, body, signal } = {}) {
  const search = new URLSearchParams(
    Object.entries(query ?? {}).filter(([, value]) => value !== undefined && value !== ''),
  ).toString()
  const token = sessions[as]?.token()
  const json = body && !(body instanceof FormData)

  let response
  try {
    response = await fetch(search ? `${path}?${search}` : path, {
      method,
      signal,
      headers: {
        ...(token && { Authorization: `Bearer ${token}` }),
        ...(json && { 'Content-Type': 'application/json' }),
      },
      body: json ? JSON.stringify(body) : body,
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(OFFLINE)
  }
  if (response.ok) return response

  const failure = await response.json().catch(() => null)
  // 令牌过期或账号已不存在时退出登录。请求期间换过账号的话，不动新账号
  if (response.status === 401 && token && sessions[as].token() === token) sessions[as].logout()
  throw new ApiError(failure?.message ?? OFFLINE, failure?.code, response.status)
}

// 返回解析后的 JSON，没有返回内容的接口得到 null
export async function api(path, options) {
  const text = await (await apiFetch(path, options)).text()
  return text ? JSON.parse(text) : null
}
