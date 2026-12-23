import { useCallback, useEffect, useState } from 'react';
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
  Assignment,
  CheckCircleOutlineOutlined,
  FactCheck,
  ReportProblem,
  SupportAgent,
} from '@mui/icons-material';
import { useNavigate } from 'react-router-dom';
import { useToast } from '../../context/ToastContext';
import { dashboardService, requestService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import { formatDateTime, formatLabel } from '../../constants';
import DashboardHeroBanner from '../../components/DashboardHeroBanner';
import EmptyState from '../../components/EmptyState';
import { DashboardSkeleton } from '../../components/LoadingSkeleton';
import StatCard from '../../components/StatCard';
import StatusBreakdownCard from '../../components/StatusBreakdownCard';
import StatusChip from '../../components/StatusChip';

export default function StaffDashboardPage() {
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [stats, setStats] = useState(null);
  const [requests, setRequests] = useState([]);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const [dashStats, allRequests] = await Promise.all([
        dashboardService.getStats(),
        requestService.getAll(),
      ]);
      setStats(dashStats);
      setRequests(Array.isArray(allRequests) ? allRequests : []);
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load staff dashboard.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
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
        eyebrow="Staff Operations"
        icon={<SupportAgent fontSize="small" />}
        title="Resolve student issues with speed and clarity."
        subtitle="Track active department queues, workflow stages, and escalations with AI assistance."
        previewMetrics={{
          canvasTitle: 'Staff Operations Canvas',
          frameLabel: 'Queue',
          totalLabel: stats?.totalRequests ?? 0,
          items: [
            { value: openCount, label: 'open queue', tone: 'primary' },
            { value: stats?.inProgressRequests ?? 0, label: 'in progress' },
            { value: stats?.escalatedRequests ?? 0, label: 'escalated', tone: 'error' },
          ],
          feedLine: `${stats?.completedTasks ?? 0} workflow tasks completed across queues.`,
        }}
        action={
          <Button
            variant="contained"
            onClick={() => navigate('/staff/requests')}
            sx={{ borderRadius: 999, px: 3, py: 1.1, bgcolor: 'text.primary', '&:hover': { bgcolor: 'primary.dark' } }}
          >
            Open Request Queue
          </Button>
        }
        secondaryAction={
          <Button
            variant="text"
            color="inherit"
            onClick={() => navigate('/staff/tasks')}
            sx={{ fontWeight: 600 }}
          >
            View Workflows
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

      <Grid container spacing={2.5} sx={{ mb: 3 }}>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={0}
            label="Total Requests"
            value={stats?.totalRequests}
            helper={`${stats?.submittedRequests ?? 0} newly submitted`}
            tone="primary"
            icon={<Assignment fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={1}
            label="In Progress"
            value={stats?.inProgressRequests}
            helper={`${stats?.assignedRequests ?? 0} assigned`}
            tone="warning"
            icon={<FactCheck fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={2}
            label="Resolved Requests"
            value={stats?.resolvedRequests}
            helper={`${stats?.completedTasks ?? 0} tasks completed`}
            tone="success"
            icon={<CheckCircleOutlineOutlined fontSize="small" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <StatCard
            index={3}
            label="Escalated / Blocked"
            value={stats?.escalatedRequests}
            helper={`${stats?.blockedTasks ?? 0} blocked tasks`}
            tone="error"
            icon={<ReportProblem fontSize="small" />}
          />
        </Grid>
      </Grid>

      <StatusBreakdownCard
        title="System Request Pipeline"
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
            gap: 1,
          }}
        >
          <Typography variant="h6">Recent Support Requests</Typography>
          <Button size="small" onClick={() => navigate('/staff/tasks')}>
            Manage Tasks
          </Button>
        </Box>

        {requests.length === 0 ? (
          <EmptyState
            icon={<Assignment />}
            title="No support requests found"
            description="Incoming student requests routed to your department will appear here."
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
                    onClick={() => navigate(`/staff/requests/${req.id}`)}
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
                      {req.studentName ||
                        req.student?.user?.name ||
                        req.studentNumber ||
                        req.student?.studentId ||
                        '—'}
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
