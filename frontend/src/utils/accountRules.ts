/** 注册与改密共用，登录时允许使用原有密码。 */
export function usernameError(value: string): string {
  return /^[a-zA-Z0-9_]{3,32}$/.test(value) ? '' : '用户名需为 3-32 位字母、数字或下划线'
}

export function passwordError(value: string): string {
  if (!value.trim()) return '密码不能全为空白'
  return value.length < 8 || value.length > 32 ? '密码长度需为 8-32 位' : ''
}
