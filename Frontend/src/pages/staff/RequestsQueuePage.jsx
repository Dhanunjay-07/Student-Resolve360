import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  FormControl,
  InputAdornment,
  InputLabel,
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
  TextField,
  Typography,
} from '@mui/material';
import { Assignment, Search } from '@mui/icons-material';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { requestService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import {
  formatDateTime,
  formatLabel,
  REQUEST_STATUSES,
  ROLES,
} from '../../constants';
import EmptyState from '../../components/EmptyState';
import { TableSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';
import StatusChip from '../../components/StatusChip';

export default function RequestsQueuePage() {
  const { role } = useAuth();
  const navigate = useNavigate();
  const { showToast } = useToast();

  const basePath = role === ROLES.ADMIN ? '/admin/requests' : '/staff/requests';

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [requests, setRequests] = useState([]);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');

  const loadRequests = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await requestService.getAll();
      setRequests(Array.isArray(data) ? data : []);
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load requests.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    loadRequests();
  }, [loadRequests]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return requests.filter((r) => {
      const matchesStatus =
        statusFilter === 'ALL' ||
        r.status === statusFilter ||
        r.backendStatus === statusFilter;
      const matchesQuery =
        !q ||
        String(r.id).includes(q) ||
        (r.ticketCode || '').toLowerCase().includes(q) ||
        (r.title || '').toLowerCase().includes(q) ||
        (r.category || '').toLowerCase().includes(q) ||
        formatLabel(r.category).toLowerCase().includes(q) ||
        (r.studentName || r.student?.user?.name || '').toLowerCase().includes(q) ||
        (r.departmentName || r.department?.departmentName || '').toLowerCase().includes(q);
      return matchesStatus && matchesQuery;
    });
  }, [requests, search, statusFilter]);

  return (
    <Box>
      <PageHeader
        title="Support Request Queue"
        subtitle="Click any request to run AI triage, assign routing, or resolve"
      />

      {loadError && (
        <Alert
          severity="error"
          sx={{ mb: 2.5 }}
          action={
            <Button color="inherit" size="small" onClick={loadRequests}>
              Retry
            </Button>
          }
        >
          {loadError}
        </Alert>
      )}

      <Paper sx={{ p: 2, mb: 2.5 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <TextField
            label="Search by ticket code, ID, title, student, category, or department"
            size="small"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            sx={{ flexGrow: 1 }}
            slotProps={{
              input: {
                startAdornment: (
                  <InputAdornment position="start">
                    <Search fontSize="small" color="action" />
                  </InputAdornment>
                ),
              },
            }}
          />
          <FormControl size="small" sx={{ minWidth: 190 }}>
            <InputLabel>Status</InputLabel>
            <Select
              label="Status"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
            >
              <MenuItem value="ALL">All Statuses</MenuItem>
              {REQUEST_STATUSES.map((s) => (
                <MenuItem key={s} value={s}>
                  {formatLabel(s)}
                </MenuItem>
              ))}
            </Select>
          </FormControl>
        </Stack>
      </Paper>

      {loading ? (
        <TableSkeleton rows={7} columns={8} />
      ) : (
        <Paper>
          {filtered.length === 0 ? (
            <EmptyState
              icon={<Assignment />}
              title="No matching requests found"
              description="Try adjusting your search query or selecting All Statuses."
              action={
                (search || statusFilter !== 'ALL') && (
                  <Button
                    variant="outlined"
                    onClick={() => {
                      setSearch('');
                      setStatusFilter('ALL');
                    }}
                  >
                    Reset Filters
                  </Button>
                )
              }
            />
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Ticket Code</TableCell>
                    <TableCell>Title</TableCell>
                    <TableCell>Student</TableCell>
                    <TableCell>Category</TableCell>
                    <TableCell>Priority</TableCell>
                    <TableCell>Status</TableCell>
                    <TableCell>Department</TableCell>
                    <TableCell>Assigned Staff</TableCell>
                    <TableCell>Created</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {filtered.map((req) => (
                    <TableRow
                      key={req.id}
                      hover
                      sx={{ cursor: 'pointer' }}
                      onClick={() => navigate(`${basePath}/${req.id}`)}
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
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        {req.assignedStaffName ||
                          req.staffName ||
                          req.staff?.user?.name ||
                          'Unassigned'}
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
      )}
    </Box>
  );
}
