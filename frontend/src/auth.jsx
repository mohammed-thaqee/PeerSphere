import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, loadSession, saveSession, setUnauthorizedHandler } from './api';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession);

  const logout = useCallback(() => {
    saveSession(null);
    setSession(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
  }, [logout]);

  // Refresh the stored profile when the app opens, in case it changed elsewhere.
  useEffect(() => {
    if (!session?.token) return;
    api('/api/users/me')
      .then((user) => {
        const next = { ...loadSession(), user };
        saveSession(next);
        setSession(next);
      })
      .catch(() => {});
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const login = useCallback(async (email, password) => {
    const res = await api('/api/auth/login', { method: 'POST', body: { email, password } });
    const next = { token: res.accessToken, user: res.user };
    saveSession(next);
    setSession(next);
  }, []);

  const updateUser = useCallback((user) => {
    const next = { ...loadSession(), user };
    saveSession(next);
    setSession(next);
  }, []);

  const value = useMemo(
    () => ({
      user: session?.user ?? null,
      signedIn: Boolean(session?.token),
      login,
      logout,
      updateUser,
      hasRole: (...roles) => roles.some((r) => session?.user?.roles?.includes(r)),
    }),
    [session, login, logout, updateUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
