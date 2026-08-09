import { useEffect, useRef } from 'react'
import { useLocation } from 'react-router-dom'

export function FocusOnNavigation() {
  const { pathname } = useLocation()
  const initialPathname = useRef(pathname)
  useEffect(() => {
    if (pathname === initialPathname.current) return
    const focusHeading = () => {
      const heading = document.querySelector<HTMLElement>('main h1')
      if (!heading) return false
      heading.tabIndex = -1
      heading.focus()
      return true
    }
    if (focusHeading()) return
    const main = document.querySelector('main')
    if (!main) return
    const observer = new MutationObserver(() => {
      if (focusHeading()) observer.disconnect()
    })
    observer.observe(main, { childList: true, subtree: true })
    return () => observer.disconnect()
  }, [pathname])
  return null
}
