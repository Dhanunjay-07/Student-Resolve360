import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Grid,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import {
  AdminPanelSettingsOutlined,
  Apartment,
  Assignment,
  FactCheck,
  Group,
  ReportProblem,
  SmartToy,
} from '@mui/icons-material';
import { useNavigate } from 'react-router-dom';
import { useToast } from '../../context/ToastContext';
import {
  aiService,
  dashboardService,
  departmentService,
  requestService,
  userService,
} from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import { formatDateTime, formatLabel } from '../../constants';
import DashboardHeroBanner from '../../components/DashboardHeroBanner';
import EmptyState from '../../components/EmptyState';
import { DashboardSkeleton } from '../../components/LoadingSkeleton';
import StatCard from '../../components/StatCard';
import StatusBreakdownCard from '../../components/StatusBreakdownCard';
import StatusChip from '../../components/StatusChip';

export default function AdminDashboardPage() {
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [stats, setStats] = useState(null);
  const [aiHealth, setAiHealth] = useState(null);
  const [usersCount, setUsersCount] = useState(0);
  const [departmentsCount, setDepartmentsCount] = useState(0);
  const [requests, setRequests] = useState([]);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const [dashStats, users, depts, reqs] = await Promise.allSettled([
        dashboardService.getStats(),
        userService.getAll(),
        departmentService.getAll(),
        requestService.getAll(),
      ]);

      if (dashStats.status === 'fulfilled') setStats(dashStats.value);
      if (users.status === 'fulfilled') setUsersCount(users.value.length);
      if (depts.status === 'fulfilled') setDepartmentsCount(depts.value.length);
      if (reqs.status === 'fulfilled') setRequests(Array.isArray(reqs.value) ? reqs.value : []);

      const allFailed = [dashStats, users, depts, reqs].every(
        (r) => r.status === 'rejected'
      );
      if (allFailed) {
        setLoadError('Unable to load admin console metrics. Please retry.');
      }
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load admin dashboard.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }

    aiService
      .checkHealth()
      .then((res) => setAiHealth(res))
      .catch(() => setAiHealth({ status: 'unavailable', gemini_configured: false }));
  }, [showToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  if (loading) {
    return <DashboardSkeleton cards={4} rows={6} />;
  }

  const openCount =
    Number(stats?.submittedRequests ?? 0) +
    Number(stats?.analyzingRequests ?? 0) +
    Number(stats?.assignedRequests ?? 0);
  const resolvedCount =
    Number(stats?.resolvedRequests ?? 0) + Number(stats?.closedRequests ?? 0);

  return (
    <Box>
      <DashboardHeroBanner
        eyebrow="Admin Console"
        icon={<AdminPanelSettingsOutlined fontSize="small" />}
        title="The support desk for students and AI triage."
        subtitle="Oversee campus routing, SLA performance, and automated resolution workflows in one calm workspace."
        previewMetrics={{
          canvasTitle: 'Admin Control Canvas',
          frameLabel: 'Requests',
          totalLabel: stats?.totalRequests ?? 0,
          items: [
            { value: openCount, label: 'open / assigned', tone: 'primary' },
            { value: stats?.inProgressRequests ?? 0, label: 'in progress' },
            { value: stats?.escalatedRequests ?? 0, label: 'escalated', tone: 'error' },
          ],
          feedLine: `${usersCount} users across ${departmentsCount} campus departments synced.`,
        }}
        action={
          <Button
            variant="contained"
            onClick={() => navigate('/admin/requests')}
            sx={{ borderRadius: 999, px: 3, py: 1.1, bgcolor: 'text.primary', '&:hover': { bgcolor: 'primary.dark' } }}
          >
            Manage &amp; Route Requests
          </Button>
        }
        secondaryAction={
          <Button
            variant="text"
            color="inherit"
            onClick={() => navigate('/admin/analytics')}
            sx={{ fontWeight: 600 }}
          >
            View Analytics
          </Button>
        }
      />

      {loadError && (
        <Alert
          severity="error"
          sx={{ mb: 3 }}
          action={
            <Button color="inherit" size="small" onClick={loadData}>
              Retry
            </Button>
          }
        >
          {loadError}
        </Alert>
      )}

      {aiHealth && (
        <Alert
          severity={
            aiHealth.status === 'ok' && aiHealth.gemini_configured
              ? 'success'
              : 'warning'
          }
          icon={<SmartToy fontSize="small" />}
          sx={{ mb: 3 }}
        >
          Python AI Service ({aiHealth.service || 'FastAPI'}):{' '}
          <strong>{formatLabel(aiHealth.status)}</strong> · Gemini Configured:{' '}
          <strong>{aiHealth.gemini_configured ? 'Yes' : 'No'}</strong>
        </Alert>
      )}

      <Grid container spacing={2.5} sx={{ mb: 3 }}>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={0}
            label="Total Requests"
            value={stats?.totalRequests}
            helper={`${stats?.submittedRequests ?? 0} submitted · ${stats?.resolvedRequests ?? 0} resolved`}
            tone="primary"
            icon={<Assignment fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={1}
            label="Total Tasks"
            value={stats?.totalTasks}
            helper={`${stats?.pendingTasks ?? 0} pending · ${stats?.inProgressTasks ?? 0} active`}
            tone="secondary"
            icon={<FactCheck fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={2}
            label="Escalated / Blocked"
            value={stats?.escalatedRequests}
            helper={`${stats?.blockedTasks ?? 0} blocked tasks`}
            tone="error"
            icon={<ReportProblem fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={3}
            label="Users & Departments"
            value={`${usersCount} / ${departmentsCount}`}
            helper="Users / Active + Inactive Depts"
            tone="success"
            icon={<Group fontSize="small" />}
          />
        </Grid>
      </Grid>

      <StatusBreakdownCard
        title="System Request Distribution"
        total={Number(stats?.totalRequests ?? 0)}
        items={[
          { label: 'Open / Assigned', count: openCount, tone: 'primary' },
          { label: 'In Progress', count: Number(stats?.inProgressRequests ?? 0), tone: 'warning' },
          { label: 'Waiting', count: Number(stats?.waitingRequests ?? 0), tone: 'neutral' },
          { label: 'Resolved / Closed', count: resolvedCount, tone: 'success' },
          { label: 'Escalated', count: Number(stats?.escalatedRequests ?? 0), tone: 'error' },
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
            flexWrap: 'wrap',
            gap: 1,
          }}
        >
          <Typography variant="h6">Recent Support Requests</Typography>
          <Stack direction="row" spacing={1}>
            <Button
              size="small"
              startIcon={<Apartment fontSize="small" />}
              onClick={() => navigate('/admin/departments')}
            >
              Departments
            </Button>
            <Button size="small" onClick={() => navigate('/admin/users')}>
              Users
            </Button>
          </Stack>
        </Box>

        {requests.length === 0 ? (
          <EmptyState
            icon={<Assignment />}
            title="No support requests in the system"
            description="Student support requests will appear here once submitted."
          />
        ) : (
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Ticket</TableCell>
                  <TableCell>Title</TableCell>
                  <TableCell>Student</TableCell>
                  <TableCell>Category</TableCell>
                  <TableCell>Priority</TableCell>
                  <TableCell>Status</TableCell>
                  <TableCell>Department</TableCell>
                  <TableCell>Created</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {requests.slice(0, 8).map((req) => (
                  <TableRow
                    key={req.id}
                    hover
                    sx={{ cursor: 'pointer' }}
                    onClick={() => navigate(`/admin/requests/${req.id}`)}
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
                    <TableCell sx={{ fontWeight: 500, maxWidth: 260 }}>
                      <Typography variant="body2" fontWeight={500} noWrap>
                        {req.title}
                      </Typography>
                    </TableCell>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>
                      {req.studentName || req.student?.user?.name || req.studentNumber || '—'}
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
