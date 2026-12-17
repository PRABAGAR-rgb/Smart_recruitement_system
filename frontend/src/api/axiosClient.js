import axios from 'axios';
import { clearAuthSession, getStoredToken } from '../utils/authStorage';

function resolveApiBaseUrl() {
  const runtimeUrl =
    typeof window !== 'undefined' ? window.__APP_CONFIG__?.API_BASE_URL?.trim() : '';
  if (runtimeUrl) {
    return runtimeUrl;
  }

  const buildTimeUrl = import.meta.env.VITE_API_BASE_URL?.trim();
  if (buildTimeUrl) {
    return buildTimeUrl;
  }

  return import.meta.env.DEV ? 'http://localhost:8080/api/v1' : '/api/v1';
}

const axiosClient = axios.create({
  baseURL: resolveApiBaseUrl(),
  timeout: 15000,
  headers: {
    Accept: 'application/json',
  },
});

axiosClient.interceptors.request.use((config) => {
  const requestUrl = config?.url || '';
  const isPublicAuthRequest =
    requestUrl.includes('/auth/login') ||
    requestUrl.includes('/auth/register') ||
    requestUrl.includes('/auth/invitations');
  const token = getStoredToken();
  if (token && !isPublicAuthRequest) {
    config.headers.Authorization = `Bearer ${token}`;
  }

  if (config.data instanceof FormData) {
    if (typeof config.headers?.delete === 'function') {
      config.headers.delete('Content-Type');
    } else if (config.headers) {
      delete config.headers['Content-Type'];
    }
  } else if (config.data !== undefined && !config.headers?.['Content-Type']) {
    if (typeof config.headers?.set === 'function') {
      config.headers.set('Content-Type', 'application/json');
    } else if (config.headers) {
      config.headers['Content-Type'] = 'application/json';
    }
  }

  return config;
});

axiosClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const config = error.config;
    const status = error.response?.status;
    const requestUrl = config?.url || '';
    const isAuthAttempt =
      requestUrl.includes('/auth/login') ||
      requestUrl.includes('/auth/register') ||
      requestUrl.includes('/auth/invitations') ||
      requestUrl.includes('/auth/me');

    if (status === 401 && !isAuthAttempt) {
      clearAuthSession();
      window.dispatchEvent(
        new CustomEvent('talentpulse:auth-expired', {
          detail:
            error.response?.data?.message ||
            'Your session has expired or is no longer valid. Please sign in again.',
        })
      );
    }

    return Promise.reject(error);
  }
);

export default axiosClient;
