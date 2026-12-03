// Every request goes through the API Gateway.
const BASE = import.meta.env.VITE_API_URL || 'http://localhost:8080';
const KEY = 'peersphere.session';

export function loadSession() {
  try {
    return JSON.parse(localStorage.getItem(KEY));
  } catch {
    return null;
  }
}

export function saveSession(session) {
  try {
    if (session) localStorage.setItem(KEY, JSON.stringify(session));
    else localStorage.removeItem(KEY);
  } catch {
    /* storage blocked: the session just lasts until the page is closed */
  }
}

let onUnauthorized = () => {};
export function setUnauthorizedHandler(fn) {
  onUnauthorized = fn;
}

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function describe(status, data) {
  if (data?.errors) {
    return Object.entries(data.errors).map(([field, msg]) => `${field}: ${msg}`).join('. ');
  }
  if (data?.detail) return data.detail;
  if (status === 401) return 'Please sign in again.';
  if (status === 403) return 'You do not have permission to do that.';
  if (status === 404) return 'That item was not found.';
  return `Request failed (${status}).`;
}

export async function api(path, { method = 'GET', body, params } = {}) {
  const session = loadSession();
  const url = new URL(BASE + path);
  if (params) {
    for (const [key, value] of Object.entries(params)) {
      if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, value);
    }
  }
  const headers = {};
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (session?.token) headers.Authorization = `Bearer ${session.token}`;

  let res;
  try {
    res = await fetch(url, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, `Cannot reach the server. Check that the API Gateway is running at ${BASE}.`);
  }
  if (res.status === 204) return null;

  let data = null;
  const text = await res.text();
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      /* not JSON */
    }
  }
  if (!res.ok) {
    if (res.status === 401 && session?.token) onUnauthorized();
    throw new ApiError(res.status, describe(res.status, data));
  }
  return data;
}
