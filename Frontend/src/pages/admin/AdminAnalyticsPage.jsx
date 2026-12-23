import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  FormControl,
  Grid,
  InputLabel,
  LinearProgress,
  MenuItem,
  Paper,
  Select,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import { alpha } from '@mui/material/styles';
import {
  AccessTime,
  Analytics as AnalyticsIcon,
  Apartment,
  Assignment,
  CheckCircleOutlineOutlined,
  ReportProblem,
} from '@mui/icons-material';
import { useToast } from '../../context/ToastContext';
import { analyticsService, departmentService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import EmptyState from '../../components/EmptyState';
import { DashboardSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';
import StatCard from '../../components/StatCard';
import StatusBreakdownCard from '../../components/StatusBreakdownCard';

export default function AdminAnalyticsPage() {
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [overview, setOverview] = useState(null);
  const [departments, setDepartments] = useState([]);
  const [departmentFilter, setDepartmentFilter] = useState('ALL');

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = {};
      if (departmentFilter === 'UNASSIGNED') {
        params.unassigned = true;
      } else if (departmentFilter !== 'ALL') {
        params.departmentId = Number(departmentFilter);
      }

      const [overviewData, deptData] = await Promise.all([
        analyticsService.getOverview(params),
        departmentService.getAll().catch(() => []),
      ]);
      setOverview(overviewData);
      if (Array.isArray(deptData)) setDepartments(deptData);
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load analytics overview.');
      setError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [departmentFilter, showToast]);

  useEffect(() => {
    loadAnalytics();
  }, [loadAnalytics]);

  const summary = overview?.summary;
  const sla = overview?.sla;
  const firstResponse = overview?.firstResponse;
  const monthlyTrends = Array.isArray(overview?.monthlyTrends)
    ? overview.monthlyTrends
    : [];
  const departmentDistribution = Array.isArray(overview?.departmentDistribution)
    ? overview.departmentDistribution
    : [];

  const totalRequests = Number(summary?.totalRequests ?? 0);
  const hasCompliance =
    sla?.compliancePercentage !== null &&
    sla?.compliancePercentage !== undefined &&
    !Number.isNaN(Number(sla.compliancePercentage));
  const complianceDisplay = hasCompliance
    ? `${Number(sla.compliancePercentage).toFixed(1)}%`
    : 'Not available';

  const hasFirstResponse =
    firstResponse?.averageHours !== null &&
    firstResponse?.averageHours !== undefined &&
    !Number.isNaN(Number(firstResponse.averageHours));
  const firstResponseDisplay = hasFirstResponse
    ? `${Number(firstResponse.averageHours).toFixed(1)} ${firstResponse.unit || 'hours'}`
    : 'Not available';

  const openTotal =
    Number(summary?.submitted ?? 0) +
    Number(summary?.analyzing ?? 0) +
    Number(summary?.assigned ?? 0);
  const resolvedTotal =
    Number(summary?.resolved ?? 0) + Number(summary?.closed ?? 0);

  return (
    <Box>
      <PageHeader
        title="Service Desk Analytics"
        subtitle="SLA compliance, first response timing, monthly trends, and department workload"
        action={
          <FormControl size="small" sx={{ minWidth: 220 }}>
            <InputLabel>Scope Filter</InputLabel>
            <Select
              label="Scope Filter"
              value={departmentFilter}
              onChange={(e) => setDepartmentFilter(e.target.value)}
            >
              <MenuItem value="ALL">All Departments</MenuItem>
              <MenuItem value="UNASSIGNED">Unassigned Only</MenuItem>
              {departments.map((d) => (
                <MenuItem key={d.id} value={String(d.id)}>
                  {d.departmentName}
                </MenuItem>
              ))}
            </Select>
          </FormControl>
        }
      />

      {error && (
        <Alert
          severity="error"
          sx={{ mb: 3 }}
          action={
            <Button color="inherit" size="small" onClick={loadAnalytics}>
              Retry
            </Button>
          }
        >
          {error}
        </Alert>
      )}

      {loading ? (
        <DashboardSkeleton cards={4} rows={5} />
      ) : !overview || totalRequests === 0 ? (
        <Paper>
          <EmptyState
            icon={<AnalyticsIcon />}
            title="No analytics data available"
            description="No support requests match this filter yet. Once requests are submitted, SLA metrics and trends will appear here."
            action={
              departmentFilter !== 'ALL' && (
                <Button variant="outlined" onClick={() => setDepartmentFilter('ALL')}>
                  Show All Departments
                </Button>
              )
            }
          />
        </Paper>
      ) : (
        <>
          <Grid container spacing={2.5} sx={{ mb: 3 }}>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <StatCard
                label="Total Requests"
                value={totalRequests}
                helper={`${resolvedTotal} resolved or closed`}
                tone="primary"
                icon={<Assignment fontSize="small" />}
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <StatCard
                label="SLA Compliance"
                value={complianceDisplay}
                helper={
                  hasCompliance
                    ? `${sla.resolvedWithinSlaCount ?? 0} of ${sla.eligibleResolvedCount ?? 0} within SLA`
                    : 'No resolved requests with SLA'
                }
                tone="success"
                icon={<CheckCircleOutlineOutlined fontSize="small" />}
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <StatCard
                label="Avg First Response"
                value={firstResponseDisplay}
                helper={
                  hasFirstResponse
                    ? `Across ${firstResponse.sampleCount ?? 0} request(s)`
                    : 'No first-response samples yet'
                }
                tone="secondary"
                icon={<AccessTime fontSize="small" />}
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <StatCard
                label="Overdue Open"
                value={sla?.overdueOpenCount ?? 'Not available'}
                helper={
                  sla?.defaultSlaHours
                    ? `Default SLA target: ${sla.defaultSlaHours}h`
                    : 'SLA target not configured'
                }
                tone="error"
                icon={<ReportProblem fontSize="small" />}
              />
            </Grid>
          </Grid>

          <StatusBreakdownCard
            title="Status Distribution"
            total={totalRequests}
            items={[
              { label: 'Open / Assigned', count: openTotal, tone: 'primary' },
              { label: 'In Progress', count: Number(summary?.inProgress ?? 0), tone: 'warning' },
              { label: 'Waiting', count: Number(summary?.waiting ?? 0), tone: 'neutral' },
              { label: 'Resolved / Closed', count: resolvedTotal, tone: 'success' },
              { label: 'Escalated', count: Number(summary?.escalated ?? 0), tone: 'error' },
            ]}
          />

          <Grid container spacing={3}>
            {/* Department Distribution */}
            <Grid size={{ xs: 12, md: 6 }}>
              <Paper sx={{ p: 3, height: '100%' }}>
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 2 }}>
                  <Apartment fontSize="small" color="primary" />
                  <Typography variant="h6">Department Distribution</Typography>
                </Stack>
                {departmentDistribution.length === 0 ? (
                  <Typography variant="body2" color="text.secondary">
                    Not available
                  </Typography>
                ) : (
                  <Stack spacing={2}>
                    {departmentDistribution.map((dept) => {
                      const count = Number(dept.requestCount ?? 0);
                      const pct = totalRequests > 0 ? Math.round((count / totalRequests) * 100) : 0;
                      return (
                        <Box key={dept.departmentId ?? dept.departmentName}>
                          <Stack
                            direction="row"
                            sx={{
                              justifyContent: 'space-between',
                              alignItems: 'baseline',
                              mb: 0.5,
                              gap: 1,
                            }}
                          >
                            <Typography variant="body2" fontWeight={500} noWrap>
                              {dept.departmentName || 'Unassigned'}
                            </Typography>
                            <Typography
                              variant="caption"
                              color="text.secondary"
                              sx={{ fontVariantNumeric: 'tabular-nums', flexShrink: 0 }}
                            >
                              {count} ({pct}%)
                            </Typography>
                          </Stack>
                          <LinearProgress
                            variant="determinate"
                            value={pct}
                            sx={(theme) => ({
                              height: 8,
                              borderRadius: 999,
                              bgcolor: alpha(theme.palette.primary.main, 0.1),
                            })}
                          />
                        </Box>
                      );
                    })}
                  </Stack>
                )}
              </Paper>
            </Grid>

            {/* Monthly Trends */}
            <Grid size={{ xs: 12, md: 6 }}>
              <Paper sx={{ height: '100%', overflow: 'hidden' }}>
                <Box sx={{ px: 3, py: 2, borderBottom: 1, borderColor: 'divider' }}>
                  <Typography variant="h6">Monthly Request Trends</Typography>
                </Box>
                {monthlyTrends.length === 0 ? (
                  <Box p={3}>
                    <Typography variant="body2" color="text.secondary">
                      Not available
                    </Typography>
                  </Box>
                ) : (
                  <TableContainer>
                    <Table size="small">
                      <TableHead>
                        <TableRow>
                          <TableCell>Month</TableCell>
                          <TableCell align="right">Submitted</TableCell>
                          <TableCell align="right">Resolved</TableCell>
                        </TableRow>
                      </TableHead>
                      <TableBody>
                        {monthlyTrends.map((row) => (
                          <TableRow key={row.month}>
                            <TableCell sx={{ fontWeight: 500 }}>{row.month}</TableCell>
                            <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                              {row.submitted ?? 'Not available'}
                            </TableCell>
                            <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                              {row.resolved ?? 'Not available'}
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </TableContainer>
                )}
              </Paper>
            </Grid>
          </Grid>
        </>
      )}
    </Box>
  );
}
