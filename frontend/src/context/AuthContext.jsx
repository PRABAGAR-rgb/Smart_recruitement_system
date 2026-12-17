import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { authApi } from '../api/authApi';
import { profileApi } from '../api/profileApi';
import {
  clearAuthSession,
  getStoredToken,
  getStoredUser,
  isTokenExpired,
  saveAuthSession,
} from '../utils/authStorage';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => {
    const stored = getStoredToken();
    return stored && !isTokenExpired(stored) ? stored : null;
  });
  const [user, setUser] = useState(() => {
    const stored = getStoredToken();
    return stored && !isTokenExpired(stored) ? getStoredUser() : null;
  });
  const [profilePicture, setProfilePicture] = useState('');
  const [loading, setLoading] = useState(true);
  const [authNotice, setAuthNotice] = useState('');
  const loadedPictureUserIdRef = useRef(null);

  const clearAuthNotice = useCallback(() => setAuthNotice(''), []);

  const updateProfilePicture = useCallback(
    (nextPicture) => {
      if (user?.id) {
        loadedPictureUserIdRef.current = user.id;
      }
      setProfilePicture(nextPicture || '');
    },
    [user?.id]
  );

  const logout = useCallback((notice = '') => {
    clearAuthSession();
    setToken(null);
    setUser(null);
    setProfilePicture('');
    loadedPictureUserIdRef.current = null;
    if (notice) {
      setAuthNotice(notice);
    }
  }, []);

  useEffect(() => {
    const handleExpired = (event) => {
      logout(
        event.detail || 'Your session has expired. Please sign in again.'
      );
    };

    window.addEventListener('talentpulse:auth-expired', handleExpired);
    return () => window.removeEventListener('talentpulse:auth-expired', handleExpired);
  }, [logout]);

  useEffect(() => {
    let active = true;

    async function verifyStoredSession() {
      const storedToken = getStoredToken();
      if (!storedToken) {
        if (active) setLoading(false);
        return;
      }

      if (isTokenExpired(storedToken)) {
        clearAuthSession();
        if (active) {
          setToken(null);
          setUser(null);
          setAuthNotice('Your previous session expired. Please sign in again.');
          setLoading(false);
        }
        return;
      }

      try {
        const res = await authApi.getCurrentUser();
        const verifiedUser = res?.data;
        if (active && verifiedUser) {
          saveAuthSession(storedToken, verifiedUser);
          setToken(storedToken);
          setUser(verifiedUser);
        }
      } catch {
        clearAuthSession();
        if (active) {
          setToken(null);
          setUser(null);
          setAuthNotice('Your previous session is no longer valid. Please sign in again.');
        }
      } finally {
        if (active) setLoading(false);
      }
    }

    verifyStoredSession();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (credentials) => {
    clearAuthSession();
    setProfilePicture('');
    loadedPictureUserIdRef.current = null;
    const res = await authApi.login(credentials);
    const {
      accessToken,
      user: loggedInUser,
      emailNotificationStatus,
      emailNotificationMessage,
    } = res.data;
    saveAuthSession(accessToken, loggedInUser);
    setToken(accessToken);
    setUser(loggedInUser);
    if (
      loggedInUser?.role === 'CANDIDATE' &&
      emailNotificationStatus === 'FAILED' &&
      emailNotificationMessage
    ) {
      setAuthNotice(emailNotificationMessage);
    } else {
      setAuthNotice('');
    }
    return loggedInUser;
  }, []);

  const register = useCallback(async (payload) => {
    clearAuthSession();
    setProfilePicture('');
    loadedPictureUserIdRef.current = null;
    const res = await authApi.register(payload);
    const {
      accessToken,
      user: registeredUser,
      emailNotificationStatus,
      emailNotificationMessage,
    } = res.data;
    saveAuthSession(accessToken, registeredUser);
    setToken(accessToken);
    setUser(registeredUser);
    if (emailNotificationStatus === 'FAILED' && emailNotificationMessage) {
      setAuthNotice(emailNotificationMessage);
    } else {
      setAuthNotice('');
    }
    return registeredUser;
  }, []);

  const refreshUser = useCallback(async () => {
    const res = await authApi.getCurrentUser();
    const freshUser = res?.data;
    if (freshUser) {
      saveAuthSession(getStoredToken(), freshUser);
      setUser(freshUser);
    }
    return freshUser;
  }, []);

  useEffect(() => {
    if (loading || !token || !user?.id) {
      setProfilePicture('');
      loadedPictureUserIdRef.current = null;
      return;
    }

    if (user.role !== 'CANDIDATE' && user.role !== 'RECRUITER' && user.role !== 'INTERVIEWER') {
      setProfilePicture('');
      return;
    }

    if (loadedPictureUserIdRef.current === user.id) {
      return;
    }

    loadedPictureUserIdRef.current = user.id;
    let active = true;

    const loader =
      user.role === 'CANDIDATE'
        ? profileApi.getCandidateProfile()
        : user.role === 'RECRUITER'
          ? profileApi.getRecruiterProfile()
          : profileApi.getInterviewerProfile();

    loader
      .then((res) => {
        if (active) {
          setProfilePicture(res?.data?.profilePicture || '');
        }
      })
      .catch(() => {
        if (active) {
          loadedPictureUserIdRef.current = null;
        }
      });

    return () => {
      active = false;
    };
  }, [loading, token, user?.id, user?.role]);

  const value = {
    token,
    user,
    profilePicture,
    loading,
    isAuthenticated: Boolean(token && user),
    authNotice,
    clearAuthNotice,
    login,
    register,
    logout,
    refreshUser,
    updateProfilePicture,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
