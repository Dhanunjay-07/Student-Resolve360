import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import { extractErrorMessage, setUnauthorizedHandler } from '../api/apiClient';
import { isSupabaseConfigured, supabase } from '../lib/supabaseClient';
import { authService } from '../services';
import { getDashboardPathForRole } from '../constants';

const AuthContext = createContext(null);

const AUTH_INIT_TIMEOUT_MS = 8000;

function withTimeout(promise, timeoutMs, label) {
  let timerId;
  const timeoutPromise = new Promise((_, reject) => {
    timerId = setTimeout(() => {
      reject(new Error(`${label} timed out after ${timeoutMs}ms`));
    }, timeoutMs);
  });
  return Promise.race([promise, timeoutPromise]).finally(() => {
    clearTimeout(timerId);
  });
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(null);
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [authError, setAuthError] = useState('');

  const inFlightSyncRef = useRef({ token: null, promise: null });
  const mountedRef = useRef(true);

  const clearAuthError = useCallback(() => {
    setAuthError('');
  }, []);

  const syncProfile = useCallback(async (activeSession) => {
    const token = activeSession?.access_token;
    if (!token) {
      if (mountedRef.current) setUser(null);
      return null;
    }

    if (
      inFlightSyncRef.current.token === token &&
      inFlightSyncRef.current.promise
    ) {
      return inFlightSyncRef.current.promise;
    }

    const syncPromise = (async () => {
      console.debug('[Auth] Syncing user profile with backend /api/auth/me');
      const profile = await authService.getMe(token);
      if (mountedRef.current) {
        setUser(profile);
        setAuthError('');
      }
      console.debug('[Auth] Profile synced:', profile?.email, profile?.role);
      return profile;
    })().finally(() => {
      if (inFlightSyncRef.current.token === token) {
        inFlightSyncRef.current = { token: null, promise: null };
      }
    });

    inFlightSyncRef.current = { token, promise: syncPromise };
    return syncPromise;
  }, []);

  const signOutQuietly = useCallback(async () => {
    if (!supabase) return;
    try {
      await withTimeout(supabase.auth.signOut(), 4000, 'Supabase signOut');
    } catch (err) {
      console.warn('[Auth] Supabase signOut warning:', err?.message || err);
    }
  }, []);

  const logout = useCallback(async () => {
    console.debug('[Auth] Signing out');
    await signOutQuietly();
    if (mountedRef.current) {
      setSession(null);
      setUser(null);
      setAuthError('');
    }
  }, [signOutQuietly]);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
    };
  }, []);

  useEffect(() => {
    setUnauthorizedHandler((reason) => {
      console.warn('[Auth] Unauthorized handler triggered:', reason);
      setSession(null);
      setUser(null);
      setAuthError(reason || 'Your session expired. Please sign in again.');
      setLoading(false);
      // Run signOut asynchronously outside interceptors/locks
      setTimeout(() => {
        signOutQuietly();
      }, 0);
    });
    return () => setUnauthorizedHandler(null);
  }, [signOutQuietly]);

  useEffect(() => {
    let active = true;

    async function initAuth() {
      console.debug('[Auth] Starting authentication initialization');
      if (!isSupabaseConfigured || !supabase) {
        console.debug('[Auth] Supabase not configured; skipping session restore');
        if (active) setLoading(false);
        return;
      }

      try {
        const { data, error } = await withTimeout(
          supabase.auth.getSession(),
          AUTH_INIT_TIMEOUT_MS,
          'Supabase getSession'
        );
        if (error) {
          throw error;
        }
        const initialSession = data?.session || null;
        if (!active) return;

        if (!initialSession?.access_token) {
          console.debug('[Auth] No persisted Supabase session found');
          setSession(null);
          setUser(null);
          return;
        }

        console.debug('[Auth] Persisted Supabase session found; verifying with backend');
        setSession(initialSession);
        try {
          await syncProfile(initialSession);
        } catch (profileErr) {
          const status = profileErr?.response?.status;
          const message = extractErrorMessage(
            profileErr,
            'Unable to verify your session with the backend.'
          );
          console.error('[Auth] Initial /api/auth/me verification failed:', status, message);
          if (!active) return;

          setSession(null);
          setUser(null);
          setAuthError(
            status === 401
              ? message || 'Your session expired or account is inactive. Please sign in again.'
              : `${message} Please verify the backend is running and sign in again.`
          );
          if (status === 401) {
            setTimeout(() => {
              signOutQuietly();
            }, 0);
          }
        }
      } catch (err) {
        console.error('[Auth] Authentication initialization failed:', err?.message || err);
        if (active) {
          setSession(null);
          setUser(null);
          setAuthError(err?.message || 'Authentication check failed. Please sign in.');
        }
      } finally {
        if (active) {
          console.debug('[Auth] Authentication initialization finished');
          setLoading(false);
        }
      }
    }

    initAuth();

    if (!supabase) {
      return () => {
        active = false;
      };
    }

    const {
      data: { subscription },
    } = supabase.auth.onAuthStateChange((event, nextSession) => {
      if (!active) return;
      console.debug('[Auth] onAuthStateChange event:', event);

      // Initial session restoration is deterministically handled by initAuth()
      if (event === 'INITIAL_SESSION') {
        return;
      }

      if (!nextSession?.access_token) {
        setSession(null);
        setUser(null);
        setLoading(false);
        return;
      }

      setSession(nextSession);

      // Defer profile sync out of Supabase's internal lock callback
      setTimeout(() => {
        if (!active) return;
        syncProfile(nextSession).catch((err) => {
          const status = err?.response?.status;
          const message = extractErrorMessage(err, 'Failed to sync user profile.');
          console.error('[Auth] Auth state profile sync failed:', status, message);
          if (!active) return;
          if (status === 401) {
            setSession(null);
            setUser(null);
            setAuthError(message);
            signOutQuietly();
          }
        });
      }, 0);
    });

    return () => {
      active = false;
      subscription.unsubscribe();
    };
  }, [syncProfile, signOutQuietly]);

  const login = useCallback(
    async ({ email, password }) => {
      if (!supabase) {
        throw new Error(
          'Supabase is not configured. Set VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY in Frontend/.env.'
        );
      }
      setAuthError('');
      const { data, error } = await supabase.auth.signInWithPassword({
        email,
        password,
      });
      if (error) {
        throw new Error(error.message || 'Invalid email or password.');
      }
      const activeSession = data?.session;
      setSession(activeSession);
      try {
        const profile = await syncProfile(activeSession);
        return { session: activeSession, user: profile };
      } catch (err) {
        setSession(null);
        setUser(null);
        throw err;
      }
    },
    [syncProfile]
  );

  const register = useCallback(
    async ({ name, email, password, phone }) => {
      if (!supabase) {
        throw new Error(
          'Supabase is not configured. Set VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY in Frontend/.env.'
        );
      }
      setAuthError('');
      const { data, error } = await supabase.auth.signUp({
        email,
        password,
        options: {
          data: {
            name,
            phone,
          },
        },
      });
      if (error) {
        throw new Error(error.message || 'Registration failed.');
      }

      if (data?.session) {
        setSession(data.session);
        const profile = await syncProfile(data.session);
        return { sessionActive: true, session: data.session, user: profile };
      }

      return {
        sessionActive: false,
        session: null,
        user: null,
        message:
          'Registration successful. Please check your email to verify your account before signing in.',
      };
    },
    [syncProfile]
  );

  const value = useMemo(
    () => ({
      session,
      user,
      role: user?.role || null,
      accessToken: session?.access_token || null,
      isAuthenticated: Boolean(session?.access_token && user),
      loading,
      authError,
      clearAuthError,
      isSupabaseConfigured,
      login,
      register,
      logout,
      getDashboardPathForRole,
    }),
    [session, user, loading, authError, clearAuthError, login, register, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return context;
}
