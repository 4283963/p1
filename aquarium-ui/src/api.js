import axios from 'axios'

const http = axios.create({
  baseURL: '/api',
  timeout: 10000
})

export const fetchTanks = () => http.get('/tanks').then(r => r.data)
export const fetchTank = (id) => http.get(`/tanks/${id}`).then(r => r.data)
export const updateTank = (id, payload) => http.put(`/tanks/${id}`, payload).then(r => r.data)
export const fetchReadings = (id, limit = 30) => http.get(`/tanks/${id}/readings`, { params: { limit } }).then(r => r.data)
export const fetchAlerts = () => http.get('/alerts').then(r => r.data)
export const resolveAlert = (id) => http.post(`/alerts/${id}/resolve`).then(r => r.data)
export const waterChanged = (id) => http.post(`/tanks/${id}/water-changed`).then(r => r.data)
