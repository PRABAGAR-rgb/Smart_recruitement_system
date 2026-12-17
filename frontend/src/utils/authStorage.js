const TOKEN_KEY = 'talentpulse_access_token';
const USER_KEY = 'talentpulse_user';

export function getStoredToken() {
  return sessionStorage.getItem(TOKEN_KEY);
}

export function getStoredUser() {
  const raw = sessionStorage.getItem(USER_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch {
    sessionStorage.removeItem(USER_KEY);
    return null;
  }
}

export function saveAuthSession(token, user) {
  if (token) {
    sessionStorage.setItem(TOKEN_KEY, token);
  }
  if (user) {
    sessionStorage.setItem(USER_KEY, JSON.stringify(user));
  }
}

export function clearAuthSession() {
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(USER_KEY);
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

export function isTokenExpired(token) {
  if (!token || typeof token !== 'string') return true;
  const parts = token.split('.');
  if (parts.length !== 3) return true;
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const payload = JSON.parse(atob(padded));
    if (!payload.exp) return true;
    return payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
}

export function getRoleDashboardPath(role) {
  switch (role) {
    case 'CANDIDATE':
      return '/candidate/dashboard';
    case 'RECRUITER':
      return '/recruiter/dashboard';
    case 'COMPANY_ADMIN':
      return '/company/dashboard';
    case 'INTERVIEWER':
      return '/interviewer/dashboard';
    case 'SUPER_ADMIN':
    case 'ADMIN':
      return '/admin/dashboard';
    default:
      return '/';
  }
}

export function isPlatformAdminRole(role) {
  return role === 'SUPER_ADMIN' || role === 'ADMIN';
}
