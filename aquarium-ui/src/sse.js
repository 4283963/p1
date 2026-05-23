export function connectAlertStream(onAlert, onOpen, onError) {
  const url = `${location.origin.replace(/^https?:\/\//, '')}`
  const proto = location.protocol === 'https:' ? 'https' : 'http'
  const streamUrl = `${proto}://${url}/stream/alerts`

  const es = new EventSource(streamUrl, { withCredentials: false })

  es.addEventListener('connected', (e) => {
    if (onOpen) onOpen(e)
  })

  es.addEventListener('alert', (e) => {
    try {
      const data = JSON.parse(e.data)
      onAlert && onAlert(data)
    } catch (err) {
      console.warn('告警消息解析失败', err)
    }
  })

  es.onerror = (e) => {
    if (es.readyState === EventSource.CLOSED) {
      onError && onError(e, 'closed')
    } else if (es.readyState === EventSource.CONNECTING) {
      onError && onError(e, 'reconnecting')
    } else {
      onError && onError(e, 'error')
    }
  }

  return es
}
