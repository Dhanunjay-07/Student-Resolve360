import axios from 'axios';
import { supabase } from '../lib/supabaseClient';

const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:6789'
).replace(/\/$/, '');

const SESSION_LOOKUP_TIMEOUT_MS = 4000;

let unauthorizedHandler = null;
let unauthorizedScheduled = false;

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
  unauthorizedScheduled = false;
}

function getSessionWithTimeout(timeoutMs = SESSION_LOOKUP_TIMEOUT_MS) {
  if (!supabase) return Promise.resolve({ data: { session: null } });
  let timerId;
  const timeoutPromise = new Promise((_, reject) => {
    timerId = setTimeout(() => {
      reject(new Error(`Supabase session lookup timed out after ${timeoutMs}ms`));
    }, timeoutMs);
  });
  return Promise.race([supabase.auth.getSession(), timeoutPromise]).finally(() => {
    clearTimeout(timerId);
  });
}

export function extractErrorMessage(error, fallback = 'Request failed') {
  const data = error?.response?.data;
  if (typeof data === 'string' && data.trim()) {
    try {
      const parsed = JSON.parse(data);
      return parsed.detail || parsed.message || parsed.error || data;
    } catch {
      return data;
    }
  }
  if (data && typeof data === 'object') {
    if (typeof data.detail === 'string' && data.detail.trim()) return data.detail;
    if (typeof data.message === 'string' && data.message.trim()) {
      try {
        const nested = JSON.parse(data.message);
        return nested.detail || nested.message || data.message;
      } catch {
        return data.message;
      }
    }
    if (typeof data.error === 'string' && data.error.trim()) return data.error;
  }
  return error?.message || fallback;
}

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

apiClient.interceptors.request.use(
  async (config) => {
    const hasAuthHeader = Boolean(
      config.headers?.Authorization || config.headers?.authorization
    );
    if (!hasAuthHeader && supabase) {
      try {
        const { data } = await getSessionWithTimeout();
        const accessToken = data?.session?.access_token;
        if (accessToken) {
          config.headers.Authorization = `Bearer ${accessToken}`;
        }
      } catch (err) {
        console.warn('[apiClient] Unable to attach Supabase token:', err?.message || err);
      }
    }
    return config;
  },
  (error) => Promise.reject(error)
);

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const requestUrl = error?.config?.url || '';
    const isAuthEndpoint =
      requestUrl.includes('/api/auth/login') ||
      requestUrl.includes('/api/auth/register') ||
      requestUrl.includes('/api/auth/me');

    if (status === 401 && !isAuthEndpoint && unauthorizedHandler && !unauthorizedScheduled) {
      unauthorizedScheduled = true;
      const reason = extractErrorMessage(error, 'Session expired. Please sign in again.');
      console.warn('[apiClient] 401 received for', requestUrl, '-', reason);
      // Defer outside any Supabase auth lock/interceptor stack
      setTimeout(() => {
        unauthorizedScheduled = false;
        unauthorizedHandler?.(reason);
      }, 0);
    }
    return Promise.reject(error);
  }
);

export default apiClient;
