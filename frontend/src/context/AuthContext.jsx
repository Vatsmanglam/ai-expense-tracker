import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { apiRequest, currentMonthStr, getToken, setToken } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [selectedMonth, setSelectedMonth] = useState(currentMonthStr());
  const [aiStatus, setAiStatus] = useState({ provider: 'fallback', model: 'gemini-flash-latest', geminiConfigured: false });

  const loadUser = useCallback(async () => {
    const token = getToken();
    if (!token) {
      setUser(null);
      setLoading(false);
      return;
    }
    try {
      const [profile, status] = await Promise.all([
        apiRequest('/api/auth/me'),
        apiRequest('/api/ai/status').catch(() => ({ provider: 'fallback', model: 'gemini-flash-latest', geminiConfigured: false })),
      ]);
      setUser(profile);
      setAiStatus(status);
    } catch {
      setToken(null);
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadUser();
    const handleUnauth = () => {
      setUser(null);
    };
    window.addEventListener('finwise:unauthorized', handleUnauth);
    return () => window.removeEventListener('finwise:unauthorized', handleUnauth);
  }, [loadUser]);

  const login = async (email, password) => {
    const res = await apiRequest('/api/auth/login', {
      method: 'POST',
      body: { email, password },
    });
    setToken(res.token);
    await loadUser();
    return res;
  };

  const register = async (fullName, email, password, monthlyIncome) => {
    const res = await apiRequest('/api/auth/register', {
      method: 'POST',
      body: {
        fullName,
        email,
        password,
        monthlyIncome: monthlyIncome ? Number(monthlyIncome) : null,
      },
    });
    setToken(res.token);
    await loadUser();
    return res;
  };

  const updateProfile = async (fullName, monthlyIncome) => {
    const updated = await apiRequest('/api/auth/me', {
      method: 'PATCH',
      body: {
        fullName,
        monthlyIncome: monthlyIncome !== '' && monthlyIncome !== null ? Number(monthlyIncome) : null,
      },
    });
    setUser(updated);
    return updated;
  };

  const logout = () => {
    setToken(null);
    setUser(null);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        selectedMonth,
        setSelectedMonth,
        aiStatus,
        login,
        register,
        updateProfile,
        logout,
        refreshUser: loadUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
