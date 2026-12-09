import AsyncStorage from '@react-native-async-storage/async-storage';

const STORAGE_TOKEN_KEY = 'tug777_session_token';
const STORAGE_API_URL_KEY = 'tug777_api_base_url';

const ENV_API_URL = (process.env.EXPO_PUBLIC_API_URL || '').trim().replace(/\/+$/, '');

let memorySessionToken: string | null = null;
let runtimeApiBaseUrl: string = ENV_API_URL;

export function getApiBaseUrl(): string {
  return (runtimeApiBaseUrl || ENV_API_URL).trim().replace(/\/+$/, '');
}

export async function setRuntimeApiBaseUrl(url: string): Promise<void> {
  const clean = url.trim().replace(/\/+$/, '');
  runtimeApiBaseUrl = clean;
  try {
    if (clean) {
      await AsyncStorage.setItem(STORAGE_API_URL_KEY, clean);
    } else {
      await AsyncStorage.removeItem(STORAGE_API_URL_KEY);
    }
  } catch {
    // Ignore storage errors
  }
}

export async function setMemorySessionToken(token: string | null): Promise<void> {
  memorySessionToken = token;
  try {
    if (token) {
      await AsyncStorage.setItem(STORAGE_TOKEN_KEY, token);
    } else {
      await AsyncStorage.removeItem(STORAGE_TOKEN_KEY);
    }
  } catch {
    // Ignore storage errors
  }
}

export function getMemorySessionToken(): string | null {
  return memorySessionToken;
}

export async function loadPersistedSession(): Promise<{
  token: string | null;
  apiBaseUrl: string;
}> {
  try {
    const [savedToken, savedUrl] = await Promise.all([
      AsyncStorage.getItem(STORAGE_TOKEN_KEY),
      AsyncStorage.getItem(STORAGE_API_URL_KEY),
    ]);
    memorySessionToken = savedToken;
    if (savedUrl && savedUrl.trim()) {
      runtimeApiBaseUrl = savedUrl.trim().replace(/\/+$/, '');
    } else {
      runtimeApiBaseUrl = ENV_API_URL;
    }
  } catch {
    // Keep defaults
  }
  return {
    token: memorySessionToken,
    apiBaseUrl: getApiBaseUrl(),
  };
}

export function resolveApiUrl(pathOrUrl: string): string {
  if (/^https?:\/\//i.test(pathOrUrl)) {
    return pathOrUrl;
  }
  const base = getApiBaseUrl();
  if (!base) {
    throw new Error(
      'EXPO_PUBLIC_API_URL no está configurado. Define la URL de tu servidor TUG777.',
    );
  }
  const normalizedPath = pathOrUrl.startsWith('/') ? pathOrUrl : `/${pathOrUrl}`;
  return `${base}${normalizedPath}`;
}

export async function tugFetch(
  pathOrUrl: string,
  init: RequestInit = {},
): Promise<Response> {
  const url = resolveApiUrl(pathOrUrl);
  const headers = new Headers(init.headers);
  headers.set('X-Requested-With', 'TUG777-Panel');
  if (memorySessionToken && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${memorySessionToken}`);
  }
  return fetch(url, {
    ...init,
    headers,
  });
}

export interface StreamCallbacks {
  onHistory: (entries: unknown[]) => void;
  onLog: (entry: unknown) => void;
  onError?: (err: string) => void;
}

export function subscribeLogsStream(callbacks: StreamCallbacks): () => void {
  let closed = false;
  let xhr: XMLHttpRequest | null = null;
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  let processedIndex = 0;

  const connect = () => {
    if (closed) return;
    const base = getApiBaseUrl();
    if (!base) return;

    const token = memorySessionToken;
    const url = token
      ? `${base}/api/logs/stream?token=${encodeURIComponent(token)}`
      : `${base}/api/logs/stream`;

    processedIndex = 0;
    xhr = new XMLHttpRequest();
    xhr.open('GET', url, true);
    xhr.setRequestHeader('Accept', 'text/event-stream');
    xhr.setRequestHeader('X-Requested-With', 'TUG777-Panel');
    if (token) {
      xhr.setRequestHeader('Authorization', `Bearer ${token}`);
    }

    xhr.onprogress = () => {
      if (closed || !xhr) return;
      const chunk = xhr.responseText.slice(processedIndex);
      if (!chunk) return;

      const lastDoubleNewline = chunk.lastIndexOf('\n\n');
      if (lastDoubleNewline === -1) return;

      const completeChunk = chunk.slice(0, lastDoubleNewline + 2);
      processedIndex += completeChunk.length;

      const blocks = completeChunk.split('\n\n');
      for (const block of blocks) {
        const lines = block.split('\n');
        for (const line of lines) {
          if (!line.startsWith('data:')) continue;
          const rawJson = line.slice(5).trim();
          if (!rawJson) continue;
          try {
            const msg = JSON.parse(rawJson) as {
              type?: 'history' | 'log';
              entries?: unknown[];
              entry?: unknown;
            };
            if (msg.type === 'history' && Array.isArray(msg.entries)) {
              callbacks.onHistory(msg.entries);
            } else if (msg.type === 'log' && msg.entry) {
              callbacks.onLog(msg.entry);
            }
          } catch {
            // Ignore malformed SSE event
          }
        }
      }
    };

    xhr.onerror = () => {
      if (closed) return;
      callbacks.onError?.('Conexión SSE interrumpida; reintentando...');
      reconnectTimer = setTimeout(connect, 4000);
    };

    xhr.onreadystatechange = () => {
      if (closed || !xhr) return;
      if (xhr.readyState === 4) {
        reconnectTimer = setTimeout(connect, 4000);
      }
    };

    xhr.send();
  };

  connect();

  return () => {
    closed = true;
    if (reconnectTimer) clearTimeout(reconnectTimer);
    if (xhr) {
      try {
        xhr.abort();
      } catch {
        // Ignore abort error
      }
    }
  };
}
