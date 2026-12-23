import { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  IconButton,
  InputAdornment,
  Link,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { alpha } from '@mui/material/styles';
import {
  EmailOutlined,
  LockOutlined,
  PersonOutlined,
  PhoneOutlined,
  SupportAgent,
  Visibility,
  VisibilityOff,
} from '@mui/icons-material';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { extractErrorMessage } from '../../api/apiClient';
import campusHero from '../../assets/campus-hero.webp';
import { HeroPanelSkyTouches, PaperPlaneSvg } from './LoginSkyAnimations';

export default function AuthPage({ initialMode = 'login' }) {
  const navigate = useNavigate();
  const shouldReduceMotion = useReducedMotion();
  const {
    login,
    register,
    authError,
    clearAuthError,
    isSupabaseConfigured,
    getDashboardPathForRole,
  } = useAuth();
  const { showToast } = useToast();

  const [tab, setTab] = useState(initialMode === 'register' ? 1 : 0);
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [infoMessage, setInfoMessage] = useState('');
  const [shakeCount, setShakeCount] = useState(0);

  const [loginForm, setLoginForm] = useState({ email: '', password: '' });
  const [registerForm, setRegisterForm] = useState({
    name: '',
    email: '',
    password: '',
    phone: '',
  });

  const triggerError = (message) => {
    setError(message);
    setShakeCount((c) => c + 1);
  };

  const handleTabChange = (nextTab) => {
    if (nextTab === tab) return;
    setTab(nextTab);
    setError('');
    setInfoMessage('');
  };

  const handleLogin = async (e) => {
    e.preventDefault();
    setError('');
    setInfoMessage('');
    if (!loginForm.email.trim() || !loginForm.password) {
      triggerError('Email and password are required.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await login({
        email: loginForm.email.trim(),
        password: loginForm.password,
      });
      showToast(`Signed in as ${res.user.name}`, 'success');
      navigate(getDashboardPathForRole(res.user.role), { replace: true });
    } catch (err) {
      triggerError(extractErrorMessage(err, 'Invalid email or password.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleRegister = async (e) => {
    e.preventDefault();
    setError('');
    setInfoMessage('');
    if (
      !registerForm.name.trim() ||
      !registerForm.email.trim() ||
      !registerForm.password
    ) {
      triggerError('Name, email, and password are required.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await register({
        name: registerForm.name.trim(),
        email: registerForm.email.trim(),
        password: registerForm.password,
        phone: registerForm.phone.trim(),
      });
      if (res.sessionActive && res.user) {
        showToast('Student account created successfully.', 'success');
        navigate(getDashboardPathForRole(res.user.role), { replace: true });
      } else {
        setInfoMessage(res.message);
        setTab(0);
        setLoginForm({ email: registerForm.email.trim(), password: '' });
      }
    } catch (err) {
      triggerError(extractErrorMessage(err, 'Registration failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  const fadeUpProps = (delaySec) =>
    shouldReduceMotion
      ? {}
      : {
          initial: { opacity: 0, y: 12 },
          animate: { opacity: 1, y: 0 },
          transition: { duration: 0.35, delay: delaySec, ease: 'easeOut' },
        };

  const glassFieldSx = (theme) => ({
    '& .MuiOutlinedInput-root': {
      minHeight: { xs: 54, md: 58 },
      borderRadius: '16px',
      bgcolor: alpha(theme.palette.navy.main, 0.03),
      backdropFilter: 'blur(8px)',
      fontSize: '1.03rem',
      transition: shouldReduceMotion
        ? 'none'
        : 'border-color 180ms ease, background-color 180ms ease, box-shadow 180ms ease',
      '& input': {
        fontSize: '1rem',
      },
      '& .MuiOutlinedInput-notchedOutline': {
        borderColor: theme.palette.divider,
      },
      '&:hover .MuiOutlinedInput-notchedOutline': {
        borderColor: alpha(theme.palette.primary.main, 0.45),
      },
      '&.Mui-focused': {
        bgcolor: alpha(theme.palette.primary.main, 0.04),
        boxShadow: `0 0 0 3.5px ${alpha(theme.palette.primary.main, 0.14)}`,
      },
      '&.Mui-focused .MuiOutlinedInput-notchedOutline': {
        borderColor: theme.palette.primary.main,
      },
    },
  });

  const submitButtonSx = (theme) => ({
    height: { xs: 52, md: 56 },
    borderRadius: '16px',
    fontSize: '1.03rem',
    fontWeight: 600,
    transition: shouldReduceMotion
      ? 'none'
      : 'transform 160ms ease, box-shadow 160ms ease, background-color 160ms ease',
    '&:hover': shouldReduceMotion
      ? undefined
      : {
          transform: 'translateY(-1px)',
          boxShadow: `0 10px 24px ${alpha(theme.palette.primary.main, 0.28)}`,
        },
  });

  return (
    <Box
      sx={{
        minHeight: '100vh',
        width: '100%',
        display: 'flex',
        flexDirection: { xs: 'column', md: 'row' },
        bgcolor: 'background.paper',
        overflowX: 'hidden',
      }}
    >
      {/* Left column: expanded form area */}
      <Box
        component="section"
        sx={{
          flex: { md: 1.05 },
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          px: { xs: 3, sm: 5, md: 7, lg: 9 },
          py: { xs: 4, md: 3 },
          overflowY: { md: 'auto' },
        }}
      >
        <Box
          key={shakeCount}
          component={motion.div}
          animate={
            !shouldReduceMotion && shakeCount > 0
              ? { x: [0, -8, 8, -5, 5, -2, 0] }
              : { x: 0 }
          }
          transition={{ duration: 0.4, ease: 'easeInOut' }}
          sx={{ width: '100%', maxWidth: 520, my: 'auto' }}
        >
          <Stack spacing={tab === 0 ? 2.75 : 2}>
            {/* Brand mark */}
            <Box component={motion.div} {...fadeUpProps(0.02)}>
              <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
                <Box
                  sx={(theme) => ({
                    width: 42,
                    height: 42,
                    borderRadius: 1.5,
                    bgcolor: alpha(theme.palette.primary.main, 0.1),
                    color: theme.palette.primary.main,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    flexShrink: 0,
                  })}
                >
                  <SupportAgent />
                </Box>
                <Typography variant="h5" sx={{ fontWeight: 600 }}>
                  Resolve360
                </Typography>
              </Stack>
            </Box>

            {/* Title & description */}
            <Box component={motion.div} {...fadeUpProps(0.08)}>
              <Typography
                variant="h1"
                sx={{
                  fontSize: { xs: '2.125rem', sm: '2.5rem', md: '2.875rem' },
                  lineHeight: 1.1,
                  fontWeight: 600,
                }}
              >
                {tab === 0 ? 'Welcome back' : 'Create account'}
              </Typography>
              <Typography
                variant="body1"
                color="text.secondary"
                sx={{ mt: 1, fontSize: { xs: '0.975rem', md: '1.0625rem' } }}
              >
                Every student issue, tracked to resolution.
              </Typography>
            </Box>

            {/* Segmented mode switch */}
            <Box
              component={motion.div}
              {...fadeUpProps(0.14)}
              role="tablist"
              aria-label="Authentication mode"
              sx={(theme) => ({
                display: 'grid',
                gridTemplateColumns: '1fr 1fr',
                gap: 0.75,
                p: 0.75,
                borderRadius: '16px',
                bgcolor: alpha(theme.palette.navy.main, 0.05),
                border: `1px solid ${theme.palette.divider}`,
              })}
            >
              {[
                { index: 0, label: 'Sign In' },
                { index: 1, label: 'Student Register' },
              ].map((item) => {
                const selected = tab === item.index;
                return (
                  <Button
                    key={item.label}
                    role="tab"
                    aria-selected={selected}
                    onClick={() => handleTabChange(item.index)}
                    sx={(theme) => ({
                      minHeight: 46,
                      px: 1.5,
                      borderRadius: '12px',
                      fontSize: { xs: '0.9rem', sm: '1rem' },
                      fontWeight: 600,
                      whiteSpace: 'nowrap',
                      bgcolor: selected
                        ? theme.palette.background.paper
                        : 'transparent',
                      color: selected
                        ? theme.palette.primary.main
                        : theme.palette.text.secondary,
                      boxShadow: selected
                        ? `0 2px 8px ${alpha(theme.palette.navy.main, 0.08)}`
                        : 'none',
                      '&:hover': {
                        bgcolor: selected
                          ? theme.palette.background.paper
                          : alpha(theme.palette.navy.main, 0.04),
                      },
                    })}
                  >
                    {item.label}
                  </Button>
                );
              })}
            </Box>

            {!isSupabaseConfigured && (
              <Alert severity="warning">
                Set <strong>VITE_SUPABASE_URL</strong> and{' '}
                <strong>VITE_SUPABASE_ANON_KEY</strong> in <code>Frontend/.env</code>{' '}
                to enable Supabase authentication.
              </Alert>
            )}

            {authError && !error && (
              <Alert severity="warning" onClose={clearAuthError}>
                {authError}
              </Alert>
            )}

            {infoMessage && <Alert severity="success">{infoMessage}</Alert>}

            {error && <Alert severity="error">{error}</Alert>}

            <AnimatePresence mode="wait" initial={false}>
              {tab === 0 ? (
                <Box
                  key="signin-form"
                  component={motion.form}
                  onSubmit={handleLogin}
                  noValidate
                  initial={shouldReduceMotion ? false : { opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={shouldReduceMotion ? undefined : { opacity: 0, y: -8 }}
                  transition={{ duration: 0.18, ease: 'easeOut' }}
                  sx={{ display: 'flex', flexDirection: 'column', gap: 2.25 }}
                >
                  <Box component={motion.div} {...fadeUpProps(0.18)}>
                    <Typography
                      variant="body2"
                      color="text.secondary"
                      fontWeight={600}
                      sx={{ mb: 0.75, fontSize: '0.925rem' }}
                    >
                      Email Address
                    </Typography>
                    <TextField
                      placeholder="Enter your email address"
                      type="email"
                      fullWidth
                      required
                      value={loginForm.email}
                      onChange={(e) =>
                        setLoginForm((prev) => ({ ...prev, email: e.target.value }))
                      }
                      sx={glassFieldSx}
                      slotProps={{
                        htmlInput: { 'aria-label': 'Email' },
                        input: {
                          startAdornment: (
                            <InputAdornment position="start">
                              <EmailOutlined color="action" />
                            </InputAdornment>
                          ),
                        },
                      }}
                    />
                  </Box>

                  <Box component={motion.div} {...fadeUpProps(0.24)}>
                    <Typography
                      variant="body2"
                      color="text.secondary"
                      fontWeight={600}
                      sx={{ mb: 0.75, fontSize: '0.925rem' }}
                    >
                      Password
                    </Typography>
                    <TextField
                      placeholder="Enter your password"
                      type={showPassword ? 'text' : 'password'}
                      fullWidth
                      required
                      value={loginForm.password}
                      onChange={(e) =>
                        setLoginForm((prev) => ({
                          ...prev,
                          password: e.target.value,
                        }))
                      }
                      sx={glassFieldSx}
                      slotProps={{
                        htmlInput: { 'aria-label': 'Password' },
                        input: {
                          startAdornment: (
                            <InputAdornment position="start">
                              <LockOutlined color="action" />
                            </InputAdornment>
                          ),
                          endAdornment: (
                            <InputAdornment position="end">
                              <IconButton
                                size="small"
                                onClick={() => setShowPassword((prev) => !prev)}
                                edge="end"
                                aria-label="Toggle password visibility"
                              >
                                {showPassword ? <VisibilityOff /> : <Visibility />}
                              </IconButton>
                            </InputAdornment>
                          ),
                        },
                      }}
                    />
                  </Box>

                  <Box component={motion.div} {...fadeUpProps(0.3)}>
                    <Button
                      type="submit"
                      variant="contained"
                      fullWidth
                      disabled={submitting || !isSupabaseConfigured}
                      startIcon={
                        submitting ? <PaperPlaneSvg size={18} /> : undefined
                      }
                      sx={(theme) => ({ ...submitButtonSx(theme), mt: 0.5 })}
                    >
                      {submitting ? 'Signing in...' : 'Sign In'}
                    </Button>
                  </Box>

                  <Typography
                    variant="body2"
                    color="text.secondary"
                    sx={{ fontSize: '0.9375rem', textAlign: 'center' }}
                  >
                    New student on campus?{' '}
                    <Link
                      component="button"
                      type="button"
                      underline="hover"
                      fontWeight={600}
                      onClick={() => handleTabChange(1)}
                    >
                      Create Student Account
                    </Link>
                  </Typography>
                </Box>
              ) : (
                <Box
                  key="register-form"
                  component={motion.form}
                  onSubmit={handleRegister}
                  noValidate
                  initial={shouldReduceMotion ? false : { opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={shouldReduceMotion ? undefined : { opacity: 0, y: -8 }}
                  transition={{ duration: 0.18, ease: 'easeOut' }}
                  sx={{ display: 'flex', flexDirection: 'column', gap: 1.5 }}
                >
                  <Box>
                    <Typography
                      variant="body2"
                      color="text.secondary"
                      fontWeight={600}
                      sx={{ mb: 0.5 }}
                    >
                      Full Name
                    </Typography>
                    <TextField
                      placeholder="Enter your full name"
                      fullWidth
                      required
                      value={registerForm.name}
                      onChange={(e) =>
                        setRegisterForm((prev) => ({ ...prev, name: e.target.value }))
                      }
                      sx={glassFieldSx}
                      slotProps={{
                        htmlInput: { 'aria-label': 'Full Name' },
                        input: {
                          startAdornment: (
                            <InputAdornment position="start">
                              <PersonOutlined color="action" />
                            </InputAdornment>
                          ),
                        },
                      }}
                    />
                  </Box>

                  <Box>
                    <Typography
                      variant="body2"
                      color="text.secondary"
                      fontWeight={600}
                      sx={{ mb: 0.5 }}
                    >
                      Email Address
                    </Typography>
                    <TextField
                      placeholder="Enter your email address"
                      type="email"
                      fullWidth
                      required
                      value={registerForm.email}
                      onChange={(e) =>
                        setRegisterForm((prev) => ({ ...prev, email: e.target.value }))
                      }
                      sx={glassFieldSx}
                      slotProps={{
                        htmlInput: { 'aria-label': 'Email' },
                        input: {
                          startAdornment: (
                            <InputAdornment position="start">
                              <EmailOutlined color="action" />
                            </InputAdornment>
                          ),
                        },
                      }}
                    />
                  </Box>

                  <Box>
                    <Typography
                      variant="body2"
                      color="text.secondary"
                      fontWeight={600}
                      sx={{ mb: 0.5 }}
                    >
                      Phone
                    </Typography>
                    <TextField
                      placeholder="Enter your phone number (optional)"
                      fullWidth
                      value={registerForm.phone}
                      onChange={(e) =>
                        setRegisterForm((prev) => ({ ...prev, phone: e.target.value }))
                      }
                      sx={glassFieldSx}
                      slotProps={{
                        htmlInput: { 'aria-label': 'Phone' },
                        input: {
                          startAdornment: (
                            <InputAdornment position="start">
                              <PhoneOutlined color="action" />
                            </InputAdornment>
                          ),
                        },
                      }}
                    />
                  </Box>

                  <Box>
                    <Typography
                      variant="body2"
                      color="text.secondary"
                      fontWeight={600}
                      sx={{ mb: 0.5 }}
                    >
                      Password
                    </Typography>
                    <TextField
                      placeholder="Create a password"
                      type={showPassword ? 'text' : 'password'}
                      fullWidth
                      required
                      value={registerForm.password}
                      onChange={(e) =>
                        setRegisterForm((prev) => ({
                          ...prev,
                          password: e.target.value,
                        }))
                      }
                      sx={glassFieldSx}
                      slotProps={{
                        htmlInput: { 'aria-label': 'Password' },
                        input: {
                          startAdornment: (
                            <InputAdornment position="start">
                              <LockOutlined color="action" />
                            </InputAdornment>
                          ),
                          endAdornment: (
                            <InputAdornment position="end">
                              <IconButton
                                size="small"
                                onClick={() => setShowPassword((prev) => !prev)}
                                edge="end"
                                aria-label="Toggle password visibility"
                              >
                                {showPassword ? <VisibilityOff /> : <Visibility />}
                              </IconButton>
                            </InputAdornment>
                          ),
                        },
                      }}
                    />
                  </Box>

                  <Button
                    type="submit"
                    variant="contained"
                    fullWidth
                    disabled={submitting || !isSupabaseConfigured}
                    startIcon={
                      submitting ? <PaperPlaneSvg size={18} /> : undefined
                    }
                    sx={(theme) => ({ ...submitButtonSx(theme), mt: 0.5 })}
                  >
                    {submitting ? 'Creating account...' : 'Create Student Account'}
                  </Button>

                  <Typography
                    variant="body2"
                    color="text.secondary"
                    sx={{ fontSize: '0.9375rem', textAlign: 'center' }}
                  >
                    Already have an account?{' '}
                    <Link
                      component="button"
                      type="button"
                      underline="hover"
                      fontWeight={600}
                      onClick={() => handleTabChange(0)}
                    >
                      Sign In
                    </Link>
                  </Typography>
                </Box>
              )}
            </AnimatePresence>
          </Stack>
        </Box>
      </Box>

      {/* Right column: clean rounded campus hero image (no bottom cards) */}
      <Box
        component="section"
        sx={{
          display: { xs: 'none', md: 'flex' },
          flex: 1,
          position: 'relative',
          p: 2,
          minHeight: '100vh',
        }}
      >
        <Box
          component={motion.div}
          initial={shouldReduceMotion ? false : { opacity: 0, x: 24 }}
          animate={{ opacity: 1, x: 0 }}
          transition={{ duration: 0.45, delay: 0.12, ease: 'easeOut' }}
          sx={{
            position: 'relative',
            width: '100%',
            height: '100%',
            borderRadius: '24px',
            overflow: 'hidden',
          }}
        >
          <Box
            component="img"
            src={campusHero}
            alt="Resolve360 campus landscape"
            sx={{
              position: 'absolute',
              inset: 0,
              width: '100%',
              height: '100%',
              display: 'block',
              objectFit: 'cover',
              objectPosition: 'center bottom',
              pointerEvents: 'none',
              userSelect: 'none',
            }}
          />

          <HeroPanelSkyTouches active={!shouldReduceMotion} />
        </Box>
      </Box>
    </Box>
  );
}
