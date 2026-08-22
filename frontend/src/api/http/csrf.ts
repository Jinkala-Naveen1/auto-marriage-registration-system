const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE'])

export function readCookie(cookieHeader: string, name: string): string | undefined {
  for (const entry of cookieHeader.split(';')) {
    const separator = entry.indexOf('=')
    if (separator < 0 || entry.slice(0, separator).trim() !== name) continue
    const encoded = entry.slice(separator + 1).trim()
    if (!encoded) return undefined
    try {
      return decodeURIComponent(encoded)
    } catch {
      return undefined
    }
  }
  return undefined
}

export function csrfHeader(method: string, cookieHeader = ''): Record<string, string> {
  if (SAFE_METHODS.has(method.toUpperCase())) return {}
  const value = readCookie(cookieHeader, 'AMRS_CSRF')
  return value ? { 'X-CSRF-Token': value } : {}
}
