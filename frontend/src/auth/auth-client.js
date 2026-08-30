const authKeys = ['accessToken', 'refreshToken', 'token', 'tokenType', 'accessTokenExpiresIn'];

export const getAccessToken = () => sessionStorage.getItem('accessToken') || sessionStorage.getItem('token');
export const getRefreshToken = () => sessionStorage.getItem('refreshToken');
export const clearAuth = () => authKeys.forEach(key => sessionStorage.removeItem(key));

export function saveAuthResponse(payload, headers) {
  if (payload) {
    sessionStorage.setItem('accessToken', payload);
    sessionStorage.setItem('token', payload);
  }
  const refreshToken = headers?.get('refresh-token');
  const tokenType = headers?.get('token-type');
  const expiresIn = headers?.get('access-token-expires-in');
  if (refreshToken) sessionStorage.setItem('refreshToken', refreshToken);
  if (tokenType) sessionStorage.setItem('tokenType', tokenType);
  if (expiresIn) sessionStorage.setItem('accessTokenExpiresIn', expiresIn);
}

function authHeaders(headers = {}) {
  const result = new Headers(headers);
  if (getAccessToken()) result.set('authorization', getAccessToken());
  if (getRefreshToken()) result.set('refresh-token', getRefreshToken());
  return result;
}

export async function authFetch(url, options = {}, allowRefresh = true) {
  let response = await fetch(url, { ...options, headers: authHeaders(options.headers) });
  if (response.status !== 401 || !allowRefresh || !getRefreshToken()) return response;
  const refreshResponse = await fetch('/api/user/refresh', {
    method: 'POST', headers: { 'refresh-token': getRefreshToken() }
  });
  const refreshResult = await refreshResponse.json().catch(() => null);
  if (!refreshResponse.ok || refreshResult?.success === false || !refreshResult?.data) {
    clearAuth();
    return response;
  }
  saveAuthResponse(refreshResult.data, refreshResponse.headers);
  return fetch(url, { ...options, headers: authHeaders(options.headers) });
}

export async function resultData(response) {
  const result = await response.json().catch(() => null);
  if (!response.ok || result?.success === false) throw new Error(result?.errorMsg || '服务暂不可用');
  return result?.data ?? result;
}
