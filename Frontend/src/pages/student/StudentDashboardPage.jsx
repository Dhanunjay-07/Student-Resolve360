import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Grid,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import {
  AddCircleOutlineOutlined,
  Assignment,
  CheckCircleOutlineOutlined,
  HourglassEmpty,
  Notifications,
  SupportAgent,
} from '@mui/icons-material';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { dashboardService, requestService, studentService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import { formatDateTime, formatLabel } from '../../constants';
import DashboardHeroBanner from '../../components/DashboardHeroBanner';
import EmptyState from '../../components/EmptyState';
import { DashboardSkeleton } from '../../components/LoadingSkeleton';
import StatCard from '../../components/StatCard';
import StatusBreakdownCard from '../../components/StatusBreakdownCard';
import StatusChip from '../../components/StatusChip';

export default function StudentDashboardPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [studentProfile, setStudentProfile] = useState(null);
  const [requests, setRequests] = useState([]);
  const [unreadNotifications, setUnreadNotifications] = useState(0);

  const loadDashboard = useCallback(async () => {
    if (!user?.id) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setLoadError('');
    try {
      const [matchedProfile, allRequests, userDash] = await Promise.all([
        studentService.getMyProfile(),
        requestService.getAll(),
        dashboardService.getUserDashboard(user.id),
      ]);
      const isComplete = Boolean(
        matchedProfile?.id &&
          matchedProfile?.studentId?.trim() &&
          matchedProfile?.course?.trim()
      );
      setStudentProfile(isComplete ? matchedProfile : null);
      setRequests(Array.isArray(allRequests) ? allRequests : []);
      setUnreadNotifications(Number(userDash?.unreadNotifications || 0));
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load student dashboard.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [user?.id, showToast]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const stats = useMemo(() => {
    const total = requests.length;
    let resolved = 0;
    let inProgress = 0;
    let pending = 0;
    let open = 0;
    for (const r of requests) {
      const st = String(r.status || '').toUpperCase();
      if (st === 'RESOLVED' || st === 'CLOSED') {
        resolved += 1;
      } else if (st === 'IN_PROGRESS') {
        inProgress += 1;
      } else if (st === 'WAITING' || st === 'PENDING') {
        pending += 1;
      } else {
        open += 1;
      }
    }
    return { total, active: total - resolved, resolved, inProgress, pending, open };
  }, [requests]);

  if (loading) {
    return <DashboardSkeleton cards={4} rows={5} />;
  }

  return (
    <Box>
      <DashboardHeroBanner
        eyebrow="Student Portal"
        icon={<SupportAgent fontSize="small" />}
        title={`Welcome, ${user?.name || 'Student'}`}
        subtitle="Submit, triage, and follow every campus support request in one calm workspace."
        previewMetrics={{
          canvasTitle: 'Student Desk Canvas',
          frameLabel: 'My Requests',
          totalLabel: stats.total,
          items: [
            { value: stats.active, label: 'active', tone: 'primary' },
            { value: stats.inProgress, label: 'in progress' },
            { value: stats.resolved, label: 'resolved' },
          ],
          feedLine: `${unreadNotifications} unread update(s) in your inbox.`,
        }}
        action={
          <Button
            variant="contained"
            startIcon={<AddCircleOutlineOutlined />}
            onClick={() => navigate('/student/submit-request')}
            sx={{ borderRadius: 999, px: 3, py: 1.1, bgcolor: 'text.primary', '&:hover': { bgcolor: 'primary.dark' } }}
          >
            New Support Request
          </Button>
        }
        secondaryAction={
          <Button
            variant="text"
            color="inherit"
            onClick={() => navigate('/student/requests')}
            sx={{ fontWeight: 600 }}
          >
            View My Requests
          </Button>
        }
      />

      {loadError && (
        <Alert
          severity="error"
          sx={{ mb: 3 }}
          action={
            <Button color="inherit" size="small" onClick={loadDashboard}>
              Retry
            </Button>
          }
        >
          {loadError}
        </Alert>
      )}

      {!studentProfile && !loadError && (
        <Alert
          severity="info"
          sx={{ mb: 3 }}
          action={
            <Button
              color="inherit"
              size="small"
              onClick={() => navigate('/student/profile')}
            >
              Complete Profile
            </Button>
          }
        >
          Complete your student profile (Student ID, course, department) before submitting support requests.
        </Alert>
      )}

      <Grid container spacing={2.5} sx={{ mb: 3 }}>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={0}
            label="Total Requests"
            value={stats.total}
            tone="primary"
            icon={<Assignment fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={1}
            label="Active Requests"
            value={stats.active}
            tone="warning"
            icon={<HourglassEmpty fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={2}
            label="Resolved"
            value={stats.resolved}
            tone="success"
            icon={<CheckCircleOutlineOutlined fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={3}
            label="Unread Alerts"
            value={unreadNotifications}
            tone="secondary"
            icon={<Notifications fontSize="small" />}
          />
        </Grid>
      </Grid>

      <StatusBreakdownCard
        title="My Requests by Status"
        total={stats.total}
        items={[
          { label: 'Open', count: stats.open, tone: 'primary' },
          { label: 'In Progress', count: stats.inProgress, tone: 'warning' },
          { label: 'Waiting', count: stats.pending, tone: 'neutral' },
          { label: 'Resolved', count: stats.resolved, tone: 'success' },
        ]}
      />

      <Paper>
        <Box
          sx={{
            px: 2.5,
            py: 2,
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            borderBottom: 1,
            borderColor: 'divider',
            gap: 1,
          }}
        >
          <Typography variant="h6">Recent Requests</Typography>
          <Button size="small" onClick={() => navigate('/student/requests')}>
            View All
          </Button>
        </Box>

        {requests.length === 0 ? (
          <EmptyState
            icon={<Assignment />}
            title="No support requests yet"
            description="Submit your first campus support request and track its progress from routing to resolution."
            action={
              <Button
                variant="contained"
                startIcon={<AddCircleOutlineOutlined />}
                onClick={() => navigate('/student/submit-request')}
              >
                New Support Request
              </Button>
            }
          />
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Ticket</TableCell>
                  <TableCell>Title</TableCell>
                  <TableCell>Category</TableCell>
                  <TableCell>Priority</TableCell>
                  <TableCell>Status</TableCell>
                  <TableCell>Department</TableCell>
                  <TableCell>Submitted</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {requests.slice(0, 6).map((req) => (
                  <TableRow
                    key={req.id}
                    hover
                    sx={{ cursor: 'pointer' }}
                    onClick={() => navigate(`/student/requests/${req.id}`)}
                  >
                    <TableCell
                      sx={{
                        fontWeight: 600,
                        whiteSpace: 'nowrap',
                        fontVariantNumeric: 'tabular-nums',
                      }}
                    >
                      {req.ticketCode || `#${req.id}`}
                    </TableCell>
                    <TableCell sx={{ fontWeight: 500, maxWidth: 280 }}>
                      <Typography variant="body2" fontWeight={500} noWrap>
                        {req.title}
                      </Typography>
                    </TableCell>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>
                      {formatLabel(req.category)}
                    </TableCell>
                    <TableCell>
                      <StatusChip value={req.priority} />
                    </TableCell>
                    <TableCell>
                      <StatusChip value={req.status} />
                    </TableCell>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>
                      {req.departmentName || req.department?.departmentName || 'Unassigned'}
                    </TableCell>
                    <TableCell sx={{ whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums' }}>
                      {formatDateTime(req.createdAt)}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        )}
      </Paper>
    </Box>
  );
}
