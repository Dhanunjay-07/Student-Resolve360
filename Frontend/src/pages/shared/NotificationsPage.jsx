import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  IconButton,
  Paper,
  Stack,
  Tooltip,
  Typography,
} from '@mui/material';
import { Close, DoneAll, Notifications } from '@mui/icons-material';
import { motion, useReducedMotion } from 'motion/react';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { notificationService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import { formatDateTime } from '../../constants';
import EmptyState from '../../components/EmptyState';
import { TableSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';
import StatusChip from '../../components/StatusChip';

function getNotificationCardSx(isRead, theme) {
  if (isRead) {
    return {
      position: 'relative',
      p: { xs: 2.25, sm: 2.75 },
      borderRadius: 2.5,
      border: `1px solid ${theme.palette.divider}`,
      bgcolor: theme.palette.background.paper,
      boxShadow: '0 4px 16px rgba(17, 24, 39, 0.04)',
      transition: 'transform 160ms ease, box-shadow 160ms ease',
      '&:hover': {
        transform: 'translateY(-1px)',
        boxShadow: '0 8px 24px rgba(17, 24, 39, 0.06)',
      },
      '@media (prefers-reduced-motion: reduce)': {
        transition: 'none',
        '&:hover': { transform: 'none' },
      },
    };
  }

  return {
    position: 'relative',
    p: { xs: 2.25, sm: 2.75 },
    borderRadius: 2.5,
    border: '1px solid rgba(186, 220, 206, 0.72)',
    backgroundColor: '#FFFFFF',
    backgroundImage:
      'radial-gradient(70% 90% at 14% 110%, rgba(246, 198, 232, 0.42) 0%, transparent 62%), radial-gradient(70% 95% at 72% 112%, rgba(173, 236, 212, 0.48) 0%, transparent 64%), linear-gradient(180deg, rgba(255,255,255,0.96) 28%, rgba(255,255,255,0.82) 100%)',
    boxShadow: '0 10px 28px rgba(17, 24, 39, 0.06), inset 0 1px 0 rgba(255,255,255,0.9)',
    backdropFilter: 'blur(12px)',
    transition: 'transform 160ms ease, box-shadow 160ms ease',
    '&:hover': {
      transform: 'translateY(-1px)',
      boxShadow: '0 14px 32px rgba(17, 24, 39, 0.09)',
    },
    '@media (prefers-reduced-motion: reduce)': {
      transition: 'none',
      '&:hover': { transform: 'none' },
    },
  };
}

export default function NotificationsPage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const shouldReduceMotion = useReducedMotion();

  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const loadNotifications = useCallback(async () => {
    if (!user?.id) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setLoadError('');
    try {
      const data = await notificationService.getByUser(user.id);
      setNotifications(Array.isArray(data) ? data : []);
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load notifications.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [user?.id, showToast]);

  useEffect(() => {
    loadNotifications();
  }, [loadNotifications]);

  const handleMarkAsRead = async (id) => {
    try {
      const updated = await notificationService.markAsRead(id);
      setNotifications((prev) =>
        prev.map((item) => (item.id === id ? updated : item))
      );
    } catch (err) {
      showToast(extractErrorMessage(err, 'Could not mark notification as read.'), 'error');
    }
  };

  const handleDelete = async (id) => {
    try {
      await notificationService.remove(id);
      setNotifications((prev) => prev.filter((item) => item.id !== id));
      showToast('Notification deleted.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Could not delete notification.'), 'error');
    }
  };

  return (
    <Box>
      <PageHeader
        title="Notifications"
        subtitle="Status updates, assignments, and escalation alerts"
      />

      {loadError && (
        <Alert
          severity="error"
          sx={{ mb: 2.5 }}
          action={
            <Button color="inherit" size="small" onClick={loadNotifications}>
              Retry
            </Button>
          }
        >
          {loadError}
        </Alert>
      )}

      {loading ? (
        <TableSkeleton rows={6} columns={5} />
      ) : notifications.length === 0 ? (
        <Paper>
          <EmptyState
            icon={<Notifications />}
            title="No notifications yet"
            description="You are all caught up. Updates on your support requests will appear here."
          />
        </Paper>
      ) : (
        <Stack spacing={2} sx={{ maxWidth: 820 }}>
          {notifications.map((n, index) => {
            const read = Boolean(n.isRead ?? n.read);
            return (
              <Box
                key={n.id}
                component={motion.div}
                initial={shouldReduceMotion ? false : { opacity: 0, y: 8 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{
                  duration: 0.2,
                  delay: Math.min(index, 7) * 0.04,
                  ease: [0.22, 1, 0.36, 1],
                }}
                sx={(theme) => getNotificationCardSx(read, theme)}
              >
                <Box
                  sx={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'flex-start',
                    gap: 1.5,
                  }}
                >
                  <Box sx={{ minWidth: 0, flexGrow: 1 }}>
                    <Typography
                      variant="subtitle1"
                      fontWeight={600}
                      sx={{ color: 'text.primary', lineHeight: 1.35 }}
                    >
                      {n.title || 'Workspace Update'}
                    </Typography>

                    {n.message && (
                      <Typography
                        variant="body2"
                        color="text.secondary"
                        sx={{ mt: 0.65, lineHeight: 1.55, overflowWrap: 'anywhere' }}
                      >
                        {n.message}
                      </Typography>
                    )}

                    <Stack
                      direction="row"
                      spacing={1}
                      sx={{
                        alignItems: 'center',
                        flexWrap: 'wrap',
                        gap: 1,
                        mt: 1.5,
                      }}
                    >
                      {n.type && <StatusChip value={n.type} />}
                      <StatusChip
                        value={read ? 'CLOSED' : 'ASSIGNED'}
                        label={read ? 'Read' : 'Unread'}
                      />
                      <Typography
                        variant="caption"
                        color="text.secondary"
                        sx={{ fontVariantNumeric: 'tabular-nums' }}
                      >
                        {formatDateTime(n.createdAt)}
                      </Typography>
                    </Stack>
                  </Box>

                  <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center', flexShrink: 0 }}>
                    {!read && (
                      <Tooltip title="Mark as read">
                        <IconButton
                          size="small"
                          color="primary"
                          onClick={() => handleMarkAsRead(n.id)}
                          aria-label="Mark as read"
                        >
                          <DoneAll fontSize="small" />
                        </IconButton>
                      </Tooltip>
                    )}
                    <Tooltip title="Dismiss notification">
                      <IconButton
                        size="small"
                        onClick={() => handleDelete(n.id)}
                        aria-label="Dismiss notification"
                        sx={{ color: 'text.secondary' }}
                      >
                        <Close fontSize="small" />
                      </IconButton>
                    </Tooltip>
                  </Stack>
                </Box>
              </Box>
            );
          })}
        </Stack>
      )}
    </Box>
  );
}
