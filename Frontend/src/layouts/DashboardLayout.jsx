import { useEffect, useMemo, useState } from 'react';
import {
  AppBar,
  Avatar,
  Badge,
  Box,
  Chip,
  Divider,
  Drawer,
  IconButton,
  List,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Menu,
  MenuItem,
  Toolbar,
  Tooltip,
  Typography,
} from '@mui/material';
import { alpha } from '@mui/material/styles';
import {
  AddCircleOutlineOutlined,
  Analytics as AnalyticsIcon,
  Apartment,
  Assignment,
  Badge as BadgeIcon,
  Dashboard,
  FactCheck,
  Group,
  Logout,
  Menu as MenuIcon,
  Notifications,
  Person,
  Route as RouteIcon,
  SmartToy,
  SupportAgent,
} from '@mui/icons-material';
import { motion, useReducedMotion } from 'motion/react';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { formatLabel, ROLES } from '../constants';
import WorkspaceFooter from '../components/WorkspaceFooter';
import { aiService, dashboardService } from '../services';

const DRAWER_WIDTH = 252;

const NAV_BY_ROLE = {
  [ROLES.STUDENT]: [
    { label: 'Dashboard', path: '/student/dashboard', icon: <Dashboard fontSize="small" /> },
    { label: 'Submit Request', path: '/student/submit-request', icon: <AddCircleOutlineOutlined fontSize="small" /> },
    { label: 'My Requests', path: '/student/requests', icon: <Assignment fontSize="small" /> },
    { label: 'Notifications', path: '/student/notifications', icon: <Notifications fontSize="small" /> },
    { label: 'Student Profile', path: '/student/profile', icon: <Person fontSize="small" /> },
  ],
  [ROLES.STAFF]: [
    { label: 'Dashboard', path: '/staff/dashboard', icon: <Dashboard fontSize="small" /> },
    { label: 'Support Requests', path: '/staff/requests', icon: <Assignment fontSize="small" /> },
    { label: 'Tasks & Workflow', path: '/staff/tasks', icon: <FactCheck fontSize="small" /> },
    { label: 'Notifications', path: '/staff/notifications', icon: <Notifications fontSize="small" /> },
  ],
  [ROLES.ADMIN]: [
    { label: 'Dashboard', path: '/admin/dashboard', icon: <Dashboard fontSize="small" /> },
    { label: 'Analytics', path: '/admin/analytics', icon: <AnalyticsIcon fontSize="small" /> },
    { label: 'Requests & Routing', path: '/admin/requests', icon: <RouteIcon fontSize="small" /> },
    { label: 'Tasks & Workflow', path: '/admin/tasks', icon: <FactCheck fontSize="small" /> },
    { label: 'Users', path: '/admin/users', icon: <Group fontSize="small" /> },
    { label: 'Departments', path: '/admin/departments', icon: <Apartment fontSize="small" /> },
    { label: 'Staff Management', path: '/admin/staff', icon: <BadgeIcon fontSize="small" /> },
    { label: 'Notifications', path: '/admin/notifications', icon: <Notifications fontSize="small" /> },
  ],
};

function getSectionMeta(pathname, role, navItems) {
  const portalLabel =
    role === ROLES.ADMIN
      ? 'Admin Console'
      : role === ROLES.STAFF
        ? 'Staff Operations'
        : 'Student Portal';

  if (/\/requests\/\d+$/.test(pathname)) {
    return { portal: portalLabel, page: 'Request Details' };
  }
  const matched = navItems.find(
    (item) => pathname === item.path || pathname.startsWith(`${item.path}/`)
  );
  return {
    portal: portalLabel,
    page: matched?.label || 'Workspace',
  };
}

export default function DashboardLayout() {
  const { user, role, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const shouldReduceMotion = useReducedMotion();

  const [mobileOpen, setMobileOpen] = useState(false);
  const [anchorEl, setAnchorEl] = useState(null);
  const [unreadCount, setUnreadCount] = useState(0);
  const [aiStatus, setAiStatus] = useState({ checked: false, ok: false, gemini: false });

  const navItems = NAV_BY_ROLE[role] || [];
  const section = useMemo(
    () => getSectionMeta(location.pathname, role, navItems),
    [location.pathname, role, navItems]
  );

  useEffect(() => {
    let active = true;
    async function loadUnreadCount() {
      if (!user?.id) return;
      try {
        const dash = await dashboardService.getUserDashboard(user.id);
        if (active) {
          setUnreadCount(Number(dash?.unreadNotifications || 0));
        }
      } catch {
        // Ignore header badge fetch errors
      }
    }
    loadUnreadCount();
    return () => {
      active = false;
    };
  }, [user?.id, location.pathname]);

  useEffect(() => {
    let active = true;
    async function loadAiStatus() {
      if (!user?.id) return;
      try {
        const ai = await aiService.checkHealth();
        if (active) {
          setAiStatus({
            checked: true,
            ok: ai?.status === 'ok',
            gemini: Boolean(ai?.gemini_configured),
          });
        }
      } catch {
        if (active) {
          setAiStatus({ checked: true, ok: false, gemini: false });
        }
      }
    }
    loadAiStatus();
    return () => {
      active = false;
    };
  }, [user?.id]);

  const notificationsPath =
    role === ROLES.ADMIN
      ? '/admin/notifications'
      : role === ROLES.STAFF
        ? '/staff/notifications'
        : '/student/notifications';

  const drawerContent = (
    <Box
      sx={{
        display: 'flex',
        flexDirection: 'column',
        height: '100%',
        color: 'text.primary',
        bgcolor: 'background.paper',
      }}
    >
      <Toolbar sx={{ px: 2.5, gap: 1.5, minHeight: 68 }}>
        <Box
          sx={(theme) => ({
            width: 36,
            height: 36,
            borderRadius: 1.5,
            bgcolor: alpha(theme.palette.primary.main, 0.12),
            border: `1px solid ${alpha(theme.palette.primary.main, 0.24)}`,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            flexShrink: 0,
          })}
        >
          <SupportAgent fontSize="small" sx={{ color: 'primary.main' }} />
        </Box>
        <Box sx={{ minWidth: 0 }}>
          <Typography
            variant="subtitle1"
            fontWeight={600}
            sx={{ color: 'text.primary', lineHeight: 1.2 }}
          >
            Resolve360
          </Typography>
          <Typography
            variant="caption"
            color="text.secondary"
          >
            Support Workspace
          </Typography>
        </Box>
      </Toolbar>

      <Divider />

      <List sx={{ px: 1.5, py: 2, flexGrow: 1, overflowY: 'auto' }}>
        {navItems.map((item) => {
          const selected =
            location.pathname === item.path ||
            location.pathname.startsWith(`${item.path}/`);
          const isNotificationsItem = item.path === notificationsPath;

          return (
            <ListItemButton
              key={item.path}
              selected={selected}
              onClick={() => {
                navigate(item.path);
                setMobileOpen(false);
              }}
              sx={(theme) => ({
                borderRadius: 1.5,
                mb: 0.5,
                px: 1.5,
                py: 1,
                color: selected
                  ? theme.palette.primary.dark
                  : theme.palette.text.secondary,
                bgcolor: selected
                  ? alpha(theme.palette.primary.main, 0.1)
                  : 'transparent',
                borderLeft: selected
                  ? `3px solid ${theme.palette.primary.main}`
                  : '3px solid transparent',
                transition: 'background-color 150ms ease, color 150ms ease',
                '&:hover': {
                  bgcolor: selected
                    ? alpha(theme.palette.primary.main, 0.14)
                    : alpha(theme.palette.primary.main, 0.05),
                  color: theme.palette.primary.dark,
                },
                '&.Mui-selected': {
                  bgcolor: alpha(theme.palette.primary.main, 0.1),
                  color: theme.palette.primary.dark,
                  '&:hover': {
                    bgcolor: alpha(theme.palette.primary.main, 0.14),
                  },
                },
              })}
            >
              <ListItemIcon
                sx={(theme) => ({
                  minWidth: 34,
                  color: selected
                    ? theme.palette.primary.main
                    : theme.palette.text.secondary,
                })}
              >
                {item.icon}
              </ListItemIcon>
              <ListItemText
                primary={item.label}
                slotProps={{
                  primary: {
                    fontSize: '0.875rem',
                    fontWeight: selected ? 600 : 500,
                    noWrap: true,
                  },
                }}
              />
              {isNotificationsItem && unreadCount > 0 && (
                <Chip
                  label={unreadCount}
                  size="small"
                  color="error"
                  sx={{
                    height: 20,
                    minWidth: 22,
                    fontSize: '0.72rem',
                    fontWeight: 600,
                    fontVariantNumeric: 'tabular-nums',
                    '& .MuiChip-label': { px: 0.75 },
                  }}
                />
              )}
            </ListItemButton>
          );
        })}
      </List>

      <Divider />

      <Box sx={{ p: 2 }}>
        <Typography
          variant="caption"
          display="block"
          color="text.secondary"
        >
          Signed in as
        </Typography>
        <Typography variant="body2" fontWeight={600} noWrap color="text.primary">
          {user?.name}
        </Typography>
        <Typography
          variant="caption"
          noWrap
          display="block"
          color="text.secondary"
        >
          {user?.email}
        </Typography>
      </Box>
    </Box>
  );

  return (
    <Box
      sx={{
        display: 'flex',
        flexDirection: 'column',
        minHeight: '100vh',
        bgcolor: 'background.default',
      }}
    >
      <AppBar
        position="fixed"
        color="inherit"
        elevation={0}
        sx={{
          width: '100%',
          left: 0,
          right: 0,
        }}
      >
        <Toolbar
          sx={{
            gap: 1.5,
            minHeight: 68,
            px: { xs: 2, sm: 3, lg: 4 },
            width: '100%',
            maxWidth: 1380,
            mx: 'auto',
          }}
        >
          <IconButton
            edge="start"
            onClick={() => setMobileOpen((prev) => !prev)}
            sx={{ display: { xs: 'inline-flex', lg: 'none' } }}
            aria-label="Open navigation"
          >
            <MenuIcon />
          </IconButton>

          {/* Left Brand */}
          <Box
            onClick={() => navigate(navItems[0]?.path || '/')}
            sx={{
              display: 'flex',
              alignItems: 'center',
              gap: 1.25,
              cursor: 'pointer',
              flexShrink: 0,
              mr: { lg: 2 },
            }}
          >
            <Box
              sx={(theme) => ({
                width: 34,
                height: 34,
                borderRadius: 1.5,
                bgcolor: alpha(theme.palette.primary.main, 0.12),
                border: `1px solid ${alpha(theme.palette.primary.main, 0.24)}`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              })}
            >
              <SupportAgent fontSize="small" sx={{ color: 'primary.main' }} />
            </Box>
            <Box sx={{ minWidth: 0 }}>
              <Typography variant="subtitle1" fontWeight={600} sx={{ lineHeight: 1.15 }}>
                Resolve360
              </Typography>
              <Typography
                variant="caption"
                color="text.secondary"
                sx={{ display: { xs: 'none', sm: 'block', lg: 'none' }, lineHeight: 1.1 }}
                noWrap
              >
                {section.page}
              </Typography>
            </Box>
          </Box>

          {/* Desktop Top Header Navigation Links */}
          <Box
            component="nav"
            aria-label="Primary navigation"
            sx={{
              display: { xs: 'none', lg: 'flex' },
              alignItems: 'center',
              gap: 0.5,
              flexGrow: 1,
              minWidth: 0,
              overflowX: 'auto',
              '&::-webkit-scrollbar': { display: 'none' },
            }}
          >
            {navItems
              .filter((item) => item.path !== notificationsPath)
              .map((item) => {
                const selected =
                  location.pathname === item.path ||
                  location.pathname.startsWith(`${item.path}/`);

                return (
                  <Box
                    key={item.path}
                    component="button"
                    type="button"
                    onClick={() => navigate(item.path)}
                    sx={(theme) => ({
                      appearance: 'none',
                      border: 'none',
                      cursor: 'pointer',
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: 0.75,
                      px: 1.35,
                      py: 0.75,
                      borderRadius: 999,
                      whiteSpace: 'nowrap',
                      fontFamily: theme.typography.fontFamily,
                      fontSize: '0.825rem',
                      fontWeight: selected ? 600 : 500,
                      bgcolor: selected
                        ? alpha(theme.palette.primary.main, 0.11)
                        : 'transparent',
                      color: selected
                        ? theme.palette.primary.dark
                        : theme.palette.text.secondary,
                      transition: 'background-color 150ms ease, color 150ms ease',
                      '&:hover': {
                        bgcolor: selected
                          ? alpha(theme.palette.primary.main, 0.15)
                          : alpha(theme.palette.primary.main, 0.06),
                        color: theme.palette.primary.dark,
                      },
                    })}
                  >
                    <span>{item.label}</span>
                  </Box>
                );
              })}
          </Box>

          <Box sx={{ flexGrow: { xs: 1, lg: 0 } }} />

          {aiStatus.checked && (
            <Tooltip
              title={
                aiStatus.ok
                  ? aiStatus.gemini
                    ? 'Python AI Service & Gemini online'
                    : 'Python AI Service online (Gemini key missing)'
                  : 'Python AI Service offline'
              }
            >
              <Chip
                icon={<SmartToy fontSize="small" />}
                label={aiStatus.ok && aiStatus.gemini ? 'AI Online' : 'AI Offline'}
                size="small"
                sx={(theme) => {
                  const online = aiStatus.ok && aiStatus.gemini;
                  const tone = online
                    ? theme.palette.secondary.main
                    : theme.palette.text.secondary;
                  return {
                    display: { xs: 'none', sm: 'inline-flex' },
                    bgcolor: alpha(tone, 0.1),
                    color: tone,
                    border: `1px solid ${alpha(tone, 0.25)}`,
                    '& .MuiChip-icon': { color: tone },
                  };
                }}
              />
            </Tooltip>
          )}

          <Chip
            label={formatLabel(role)}
            size="small"
            sx={(theme) => ({
              bgcolor: alpha(theme.palette.primary.main, 0.1),
              color: theme.palette.primary.main,
              border: `1px solid ${alpha(theme.palette.primary.main, 0.22)}`,
            })}
          />

          <Tooltip title="Notifications">
            <IconButton
              onClick={() => navigate(notificationsPath)}
              size="small"
              aria-label="Notifications"
            >
              <Badge badgeContent={unreadCount} color="error">
                <Notifications fontSize="small" />
              </Badge>
            </IconButton>
          </Tooltip>

          <IconButton
            onClick={(e) => setAnchorEl(e.currentTarget)}
            size="small"
            aria-label="Account menu"
          >
            <Avatar
              sx={{
                width: 34,
                height: 34,
                bgcolor: 'primary.main',
                fontSize: '0.875rem',
                fontWeight: 600,
              }}
            >
              {(user?.name || 'U').charAt(0).toUpperCase()}
            </Avatar>
          </IconButton>

          <Menu
            anchorEl={anchorEl}
            open={Boolean(anchorEl)}
            onClose={() => setAnchorEl(null)}
            anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
            transformOrigin={{ vertical: 'top', horizontal: 'right' }}
          >
            <Box sx={{ px: 2, py: 1.25, maxWidth: 240 }}>
              <Typography variant="subtitle2" noWrap>
                {user?.name}
              </Typography>
              <Typography variant="caption" color="text.secondary" noWrap display="block">
                {user?.email}
              </Typography>
            </Box>
            <Divider />
            <MenuItem
              onClick={() => {
                setAnchorEl(null);
                logout();
                navigate('/login');
              }}
            >
              <ListItemIcon>
                <Logout fontSize="small" />
              </ListItemIcon>
              Sign out
            </MenuItem>
          </Menu>
        </Toolbar>
      </AppBar>

      <Box component="nav">
        <Drawer
          variant="temporary"
          open={mobileOpen}
          onClose={() => setMobileOpen(false)}
          ModalProps={{ keepMounted: true }}
          sx={{
            display: { xs: 'block', lg: 'none' },
            '& .MuiDrawer-paper': { width: DRAWER_WIDTH },
          }}
        >
          {drawerContent}
        </Drawer>
      </Box>

      <Box
        component="main"
        sx={{
          flexGrow: 1,
          minWidth: 0,
          width: '100%',
          p: { xs: 2, sm: 3, lg: 4 },
          mt: '68px',
        }}
      >
        <Box
          key={location.pathname}
          component={motion.div}
          initial={shouldReduceMotion ? false : { opacity: 0 }}
          animate={{ opacity: 1 }}
          transition={{ duration: 0.2, ease: 'easeOut' }}
          sx={{ maxWidth: 1320, mx: 'auto', minWidth: 0 }}
        >
          <Outlet />
        </Box>
      </Box>

      <WorkspaceFooter
        navItems={navItems}
        onNavigate={(path) => navigate(path)}
        onSignOut={() => {
          logout();
          navigate('/login');
        }}
        aiStatus={aiStatus}
        role={role}
      />
    </Box>
  );
}
