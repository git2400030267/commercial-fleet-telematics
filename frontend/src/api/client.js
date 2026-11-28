import axios from 'axios';
export const api = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080', headers: { 'Content-Type': 'application/json' } });
api.interceptors.request.use(config => { const token = localStorage.getItem('fleet_token'); if (token) config.headers.Authorization = `Bearer ${token}`; return config; });
api.interceptors.response.use(response => response, error => { if (error.response?.status === 401 && !location.pathname.startsWith('/login') && !location.pathname.startsWith('/register')) { localStorage.removeItem('fleet_token'); localStorage.removeItem('fleet_user'); location.assign('/login'); } return Promise.reject(error); });
export const messageOf = error => error.response?.data?.detail || error.response?.data?.message || error.message || 'Request failed';
