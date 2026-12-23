import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  FormControl,
  FormControlLabel,
  Grid,
  IconButton,
  InputAdornment,
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Stack,
  Switch,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import { alpha } from '@mui/material/styles';
import {
  Add,
  Badge as BadgeIcon,
  Block,
  CheckCircle,
  Delete,
  Edit,
  Search,
  Visibility,
} from '@mui/icons-material';
import { useToast } from '../../context/ToastContext';
import { departmentService, staffService, userService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import { ROLES } from '../../constants';
import ConfirmDialog from '../../components/ConfirmDialog';
import EmptyState from '../../components/EmptyState';
import { TableSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';
import StatusChip from '../../components/StatusChip';

const EMPTY_FORM = {
  name: '',
  email: '',
  password: '',
  phone: '',
  employeeId: '',
  departmentId: '',
  designation: '',
  available: true,
};

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export default function StaffDirectoryPage() {
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [staffList, setStaffList] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [searchQuery, setSearchQuery] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('ALL');

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingStaff, setEditingStaff] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const [viewingStaff, setViewingStaff] = useState(null);
  const [statusTarget, setStatusTarget] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const [directory, depts] = await Promise.all([
        staffService.getDirectory(),
        departmentService.getAll(),
      ]);
      setStaffList(Array.isArray(directory) ? directory : []);
      setDepartments(Array.isArray(depts) ? depts : []);
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load staff management data.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filteredStaff = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    return staffList.filter((item) => {
      const matchesDept =
        departmentFilter === 'ALL' || String(item.departmentId || '') === departmentFilter;
      if (!matchesDept) return false;
      if (!query) return true;
      return (
        (item.name || '').toLowerCase().includes(query) ||
        (item.email || '').toLowerCase().includes(query) ||
        (item.employeeId || '').toLowerCase().includes(query) ||
        (item.designation || '').toLowerCase().includes(query) ||
        (item.departmentName || '').toLowerCase().includes(query)
      );
    });
  }, [staffList, searchQuery, departmentFilter]);

  const openCreate = () => {
    setEditingStaff(null);
    setForm(EMPTY_FORM);
    setFormError('');
    setDialogOpen(true);
  };

  const openEdit = (staff) => {
    setEditingStaff(staff);
    setForm({
      name: staff.name || '',
      email: staff.email || '',
      password: '',
      phone: staff.phone || '',
      employeeId: staff.employeeId || '',
      departmentId: staff.departmentId ? String(staff.departmentId) : '',
      designation: staff.designation || '',
      available: Boolean(staff.available),
    });
    setFormError('');
    setDialogOpen(true);
  };

  const validateForm = () => {
    const trimmedName = form.name.trim();
    const trimmedEmail = form.email.trim().toLowerCase();
    const trimmedEmployeeId = form.employeeId.trim();

    if (!trimmedName) return 'Full name is required.';
    if (!trimmedEmail || !EMAIL_PATTERN.test(trimmedEmail)) {
      return 'Please enter a valid email address.';
    }
    if (!editingStaff && (!form.password || form.password.length < 6)) {
      return 'Initial password must be at least 6 characters.';
    }
    if (!trimmedEmployeeId) return 'Employee ID is required.';
    if (!form.departmentId) return 'Department is required.';
    if (!form.designation.trim()) return 'Designation is required.';

    const duplicateEmail = staffList.find(
      (s) =>
        s.id !== editingStaff?.id &&
        (s.email || '').trim().toLowerCase() === trimmedEmail
    );
    if (duplicateEmail) {
      return `A staff member with email "${trimmedEmail}" already exists.`;
    }

    const duplicateEmployeeId = staffList.find(
      (s) =>
        s.id !== editingStaff?.id &&
        (s.employeeId || '').trim().toLowerCase() === trimmedEmployeeId.toLowerCase()
    );
    if (duplicateEmployeeId) {
      return `Employee ID "${trimmedEmployeeId}" is already assigned.`;
    }

    return '';
  };

  const handleSave = async (e) => {
    e.preventDefault();
    const validationError = validateForm();
    if (validationError) {
      setFormError(validationError);
      return;
    }

    setFormError('');
    setSaving(true);
    try {
      if (editingStaff) {
        if (editingStaff.userId) {
          await userService.update(editingStaff.userId, {
            name: form.name.trim(),
            email: form.email.trim().toLowerCase(),
            phone: form.phone.trim(),
            role: ROLES.STAFF,
            departmentId: Number(form.departmentId),
            staffId: form.employeeId.trim(),
            jobTitle: form.designation.trim(),
            available: Boolean(form.available),
          });
        } else {
          await staffService.update(editingStaff.id, {
            department: { id: Number(form.departmentId) },
            employeeId: form.employeeId.trim(),
            designation: form.designation.trim(),
            available: Boolean(form.available),
          });
        }
        showToast('Staff member updated successfully.', 'success');
      } else {
        await userService.create({
          name: form.name.trim(),
          email: form.email.trim().toLowerCase(),
          password: form.password,
          phone: form.phone.trim(),
          role: ROLES.STAFF,
          departmentId: Number(form.departmentId),
          staffId: form.employeeId.trim(),
          jobTitle: form.designation.trim(),
          available: Boolean(form.available),
          active: true,
        });
        showToast('Staff member created and provisioned via Supabase Auth.', 'success');
      }
      setDialogOpen(false);
      await loadData();
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to save staff member.');
      setFormError(msg);
      showToast(msg, 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmStatusChange = async () => {
    if (!statusTarget?.userId) return;
    const nextActive = !statusTarget.active;
    setSaving(true);
    try {
      await userService.updateStatus(statusTarget.userId, nextActive);
      setStaffList((prev) =>
        prev.map((item) =>
          item.id === statusTarget.id ? { ...item, active: nextActive } : item
        )
      );
      showToast(
        nextActive ? 'Staff account activated.' : 'Staff account deactivated.',
        'success'
      );
      setStatusTarget(null);
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to update staff account status.'), 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setSaving(true);
    try {
      await staffService.remove(deleteTarget.id);
      setStaffList((prev) => prev.filter((s) => s.id !== deleteTarget.id));
      setDeleteTarget(null);
      showToast('Staff profile removed.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to remove staff profile.'), 'error');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Staff Management"
        subtitle="Create staff accounts securely, assign departments, and manage availability and access"
        action={
          <Button variant="contained" startIcon={<Add />} onClick={openCreate}>
            Add Staff
          </Button>
        }
      />

      {loadError && (
        <Alert
          severity="error"
          sx={{ mb: 2.5 }}
          action={
            <Button color="inherit" size="small" onClick={loadData}>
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
            size="small"
            fullWidth
            placeholder="Search by name, email, employee ID, designation..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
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
          <FormControl size="small" sx={{ minWidth: { xs: '100%', sm: 240 } }}>
            <InputLabel>Department</InputLabel>
            <Select
              label="Department"
              value={departmentFilter}
              onChange={(e) => setDepartmentFilter(e.target.value)}
            >
              <MenuItem value="ALL">All Departments</MenuItem>
              {departments.map((d) => (
                <MenuItem key={d.id} value={String(d.id)}>
                  {d.departmentName}
                </MenuItem>
              ))}
            </Select>
          </FormControl>
        </Stack>
      </Paper>

      {loading ? (
        <TableSkeleton rows={6} columns={8} />
      ) : (
        <Paper>
          {filteredStaff.length === 0 ? (
            <EmptyState
              icon={<BadgeIcon />}
              title={
                staffList.length === 0
                  ? 'No staff members found'
                  : 'No staff members match the current filter'
              }
              description={
                staffList.length === 0
                  ? 'Add staff members and assign them to departments for request handling.'
                  : 'Try clearing your search or selecting All Departments.'
              }
              action={
                staffList.length === 0 ? (
                  <Button variant="contained" startIcon={<Add />} onClick={openCreate}>
                    Add Staff
                  </Button>
                ) : (
                  <Button
                    variant="outlined"
                    onClick={() => {
                      setSearchQuery('');
                      setDepartmentFilter('ALL');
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
                    <TableCell>Employee ID</TableCell>
                    <TableCell>Full Name</TableCell>
                    <TableCell>Email</TableCell>
                    <TableCell>Department</TableCell>
                    <TableCell>Designation</TableCell>
                    <TableCell>Workload</TableCell>
                    <TableCell>Availability</TableCell>
                    <TableCell>Account</TableCell>
                    <TableCell align="right">Actions</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {filteredStaff.map((s) => {
                    const isActive = s.active !== false;
                    const workload = s.assignedWorkload ?? 0;
                    return (
                      <TableRow key={s.id} hover>
                        <TableCell sx={{ fontWeight: 600, whiteSpace: 'nowrap' }}>
                          {s.employeeId || '—'}
                        </TableCell>
                        <TableCell sx={{ fontWeight: 500, maxWidth: 180 }}>
                          <Typography variant="body2" fontWeight={500} noWrap>
                            {s.name || '—'}
                          </Typography>
                        </TableCell>
                        <TableCell sx={{ maxWidth: 220 }}>
                          <Typography variant="body2" noWrap>
                            {s.email || '—'}
                          </Typography>
                        </TableCell>
                        <TableCell sx={{ whiteSpace: 'nowrap' }}>
                          {s.departmentName || 'Unassigned'}
                        </TableCell>
                        <TableCell sx={{ maxWidth: 180 }}>
                          <Typography variant="body2" noWrap>
                            {s.designation || '—'}
                          </Typography>
                        </TableCell>
                        <TableCell>
                          <Chip
                            label={`${workload} active`}
                            size="small"
                            sx={(theme) => {
                              const tone =
                                workload > 0
                                  ? theme.palette.primary.main
                                  : theme.palette.text.secondary;
                              return {
                                bgcolor: alpha(tone, 0.1),
                                color: tone,
                                border: `1px solid ${alpha(tone, 0.22)}`,
                                fontVariantNumeric: 'tabular-nums',
                              };
                            }}
                          />
                        </TableCell>
                        <TableCell>
                          <StatusChip
                            value={s.available ? 'RESOLVED' : 'CLOSED'}
                            label={s.available ? 'Available' : 'Unavailable'}
                          />
                        </TableCell>
                        <TableCell>
                          <StatusChip
                            value={isActive ? 'ASSIGNED' : 'WAITING'}
                            label={isActive ? 'Active' : 'Inactive'}
                          />
                        </TableCell>
                        <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                          <Tooltip title="View Details">
                            <IconButton size="small" onClick={() => setViewingStaff(s)}>
                              <Visibility fontSize="small" />
                            </IconButton>
                          </Tooltip>
                          <Tooltip title="Edit Staff">
                            <IconButton size="small" onClick={() => openEdit(s)}>
                              <Edit fontSize="small" />
                            </IconButton>
                          </Tooltip>
                          {s.userId && (
                            <Tooltip title={isActive ? 'Deactivate Account' : 'Activate Account'}>
                              <IconButton
                                size="small"
                                color={isActive ? 'warning' : 'success'}
                                onClick={() => setStatusTarget({ ...s, active: isActive })}
                              >
                                {isActive ? (
                                  <Block fontSize="small" />
                                ) : (
                                  <CheckCircle fontSize="small" />
                                )}
                              </IconButton>
                            </Tooltip>
                          )}
                          <Tooltip title="Delete Staff Profile">
                            <IconButton
                              size="small"
                              color="error"
                              onClick={() => setDeleteTarget(s)}
                            >
                              <Delete fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        </TableCell>
                      </TableRow>
                    );
                  })}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Paper>
      )}

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>{editingStaff ? 'Edit Staff Member' : 'Add Staff Member'}</DialogTitle>
        <Box component="form" onSubmit={handleSave} noValidate>
          <DialogContent>
            <Stack spacing={2}>
              {formError && <Alert severity="error">{formError}</Alert>}

              <Grid container spacing={2}>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    label="Full Name"
                    size="small"
                    fullWidth
                    required
                    value={form.name}
                    onChange={(e) => setForm((p) => ({ ...p, name: e.target.value }))}
                  />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    label="Email"
                    type="email"
                    size="small"
                    fullWidth
                    required
                    disabled={Boolean(editingStaff)}
                    value={form.email}
                    onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))}
                  />
                </Grid>
              </Grid>

              {!editingStaff && (
                <Grid container spacing={2}>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      label="Initial Password"
                      type="password"
                      size="small"
                      fullWidth
                      required
                      helperText="Minimum 6 characters for Supabase login"
                      value={form.password}
                      onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      label="Phone"
                      size="small"
                      fullWidth
                      value={form.phone}
                      onChange={(e) => setForm((p) => ({ ...p, phone: e.target.value }))}
                    />
                  </Grid>
                </Grid>
              )}

              {editingStaff && (
                <TextField
                  label="Phone"
                  size="small"
                  fullWidth
                  value={form.phone}
                  onChange={(e) => setForm((p) => ({ ...p, phone: e.target.value }))}
                />
              )}

              <Grid container spacing={2}>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    label="Employee ID"
                    size="small"
                    fullWidth
                    required
                    placeholder="e.g. STF-1001"
                    value={form.employeeId}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, employeeId: e.target.value }))
                    }
                  />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <FormControl size="small" fullWidth required>
                    <InputLabel>Department</InputLabel>
                    <Select
                      label="Department"
                      value={form.departmentId}
                      onChange={(e) =>
                        setForm((p) => ({ ...p, departmentId: e.target.value }))
                      }
                    >
                      {departments.map((d) => (
                        <MenuItem key={d.id} value={String(d.id)}>
                          {d.departmentName}
                        </MenuItem>
                      ))}
                    </Select>
                  </FormControl>
                </Grid>
              </Grid>

              <TextField
                label="Designation"
                size="small"
                fullWidth
                required
                placeholder="e.g. Examination Officer"
                value={form.designation}
                onChange={(e) =>
                  setForm((p) => ({ ...p, designation: e.target.value }))
                }
              />

              <FormControlLabel
                control={
                  <Switch
                    checked={form.available}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, available: e.target.checked }))
                    }
                  />
                }
                label="Available for Auto-Assignment"
              />
            </Stack>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2.5, gap: 1 }}>
            <Button onClick={() => setDialogOpen(false)} disabled={saving} variant="outlined" color="inherit">
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={saving}>
              {saving ? 'Saving...' : editingStaff ? 'Save Changes' : 'Create Staff'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>

      <Dialog
        open={Boolean(viewingStaff)}
        onClose={() => setViewingStaff(null)}
        maxWidth="xs"
        fullWidth
      >
        <DialogTitle>Staff Details</DialogTitle>
        <DialogContent dividers>
          {viewingStaff && (
            <Stack spacing={1.5}>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Full Name
                </Typography>
                <Typography variant="body1" fontWeight={600} sx={{ overflowWrap: 'anywhere' }}>
                  {viewingStaff.name || '—'}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Email
                </Typography>
                <Typography variant="body2" sx={{ overflowWrap: 'anywhere' }}>
                  {viewingStaff.email || '—'}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Phone
                </Typography>
                <Typography variant="body2">{viewingStaff.phone || '—'}</Typography>
              </Box>
              <Divider />
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Employee ID
                </Typography>
                <Typography variant="body2" fontWeight={500}>
                  {viewingStaff.employeeId || '—'}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Department
                </Typography>
                <Typography variant="body2">
                  {viewingStaff.departmentName || 'Unassigned'}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Designation
                </Typography>
                <Typography variant="body2">{viewingStaff.designation || '—'}</Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Assigned Active Workload
                </Typography>
                <Typography
                  variant="body2"
                  fontWeight={500}
                  sx={{ fontVariantNumeric: 'tabular-nums' }}
                >
                  {viewingStaff.assignedWorkload ?? 0} open request(s)
                </Typography>
              </Box>
              <Stack direction="row" spacing={1} pt={0.5}>
                <StatusChip
                  value={viewingStaff.available ? 'RESOLVED' : 'CLOSED'}
                  label={viewingStaff.available ? 'Available' : 'Unavailable'}
                />
                <StatusChip
                  value={viewingStaff.active !== false ? 'ASSIGNED' : 'WAITING'}
                  label={viewingStaff.active !== false ? 'Active Account' : 'Inactive Account'}
                />
              </Stack>
            </Stack>
          )}
        </DialogContent>
        <DialogActions sx={{ px: 3, py: 2, gap: 1 }}>
          <Button onClick={() => setViewingStaff(null)} variant="outlined" color="inherit">
            Close
          </Button>
          {viewingStaff && (
            <Button
              variant="contained"
              onClick={() => {
                const target = viewingStaff;
                setViewingStaff(null);
                openEdit(target);
              }}
            >
              Edit
            </Button>
          )}
        </DialogActions>
      </Dialog>

      <ConfirmDialog
        open={Boolean(statusTarget)}
        title={statusTarget?.active ? 'Deactivate Staff Account' : 'Activate Staff Account'}
        message={
          statusTarget?.active
            ? `Deactivate "${statusTarget?.name}"? They will no longer be able to access Resolve360 APIs.`
            : `Activate "${statusTarget?.name}" so they can access Resolve360 again?`
        }
        confirmLabel={statusTarget?.active ? 'Deactivate' : 'Activate'}
        loading={saving}
        onClose={() => setStatusTarget(null)}
        onConfirm={handleConfirmStatusChange}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete Staff Profile"
        message={`Delete staff profile for "${deleteTarget?.name || deleteTarget?.employeeId}"?`}
        confirmLabel="Delete"
        loading={saving}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleDelete}
      />
    </Box>
  );
}
