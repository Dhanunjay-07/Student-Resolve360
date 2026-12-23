import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  IconButton,
  Paper,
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
import { Add, Apartment, Delete, Edit, PlaylistAddCheck } from '@mui/icons-material';
import { useToast } from '../../context/ToastContext';
import { departmentService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import ConfirmDialog from '../../components/ConfirmDialog';
import EmptyState from '../../components/EmptyState';
import { TableSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';
import StatusChip from '../../components/StatusChip';

const EMPTY_FORM = {
  code: '',
  departmentName: '',
  description: '',
  contactEmail: '',
  contactNumber: '',
  active: true,
};

export default function DepartmentsPage() {
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [departments, setDepartments] = useState([]);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingDept, setEditingDept] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [saving, setSaving] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [initConfirmOpen, setInitConfirmOpen] = useState(false);
  const [initializingDefaults, setInitializingDefaults] = useState(false);
  const [initSummary, setInitSummary] = useState(null);

  const loadDepartments = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await departmentService.getAll();
      setDepartments(Array.isArray(data) ? data : []);
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load departments.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    loadDepartments();
  }, [loadDepartments]);

  const openCreate = () => {
    setEditingDept(null);
    setForm(EMPTY_FORM);
    setDialogOpen(true);
  };

  const openEdit = (dept) => {
    setEditingDept(dept);
    setForm({
      code: dept.code || '',
      departmentName: dept.departmentName || '',
      description: dept.description || '',
      contactEmail: dept.contactEmail || '',
      contactNumber: dept.contactNumber || '',
      active: Boolean(dept.active),
    });
    setDialogOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!form.departmentName.trim()) {
      showToast('Department name is required.', 'warning');
      return;
    }
    setSaving(true);
    const payload = {
      code: form.code.trim() ? form.code.trim().toUpperCase() : '',
      departmentName: form.departmentName.trim(),
      description: form.description.trim(),
      contactEmail: form.contactEmail.trim(),
      contactNumber: form.contactNumber.trim(),
      active: form.active,
    };
    try {
      if (editingDept) {
        const updated = await departmentService.update(editingDept.id, payload);
        setDepartments((prev) =>
          prev.map((d) => (d.id === editingDept.id ? updated : d))
        );
        showToast('Department updated.', 'success');
      } else {
        const created = await departmentService.create(payload);
        setDepartments((prev) => [...prev, created]);
        showToast('Department created.', 'success');
      }
      setDialogOpen(false);
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to save department.'), 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleInitializeDefaults = async () => {
    setInitializingDefaults(true);
    try {
      const result = await departmentService.initializeDefaults();
      if (Array.isArray(result?.departments)) {
        setDepartments(result.departments);
      } else {
        await loadDepartments();
      }
      const createdCount = Number(result?.createdCount ?? 0);
      const skippedCount = Number(result?.skippedCount ?? 0);
      const message =
        result?.message ||
        `Initialized default departments: ${createdCount} created, ${skippedCount} already existed.`;
      setInitSummary({ createdCount, skippedCount, message });
      setInitConfirmOpen(false);
      showToast(message, 'success');
    } catch (err) {
      showToast(
        extractErrorMessage(err, 'Failed to initialize default departments.'),
        'error'
      );
    } finally {
      setInitializingDefaults(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setSaving(true);
    try {
      await departmentService.remove(deleteTarget.id);
      setDepartments((prev) => prev.filter((d) => d.id !== deleteTarget.id));
      setDeleteTarget(null);
      showToast('Department deleted.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to delete department.'), 'error');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Departments"
        subtitle="Configure university support departments used for routing and AI classification"
        action={
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
            <Button
              variant="outlined"
              startIcon={<PlaylistAddCheck />}
              onClick={() => setInitConfirmOpen(true)}
              disabled={initializingDefaults}
            >
              Initialize Default Departments
            </Button>
            <Button variant="contained" startIcon={<Add />} onClick={openCreate}>
              New Department
            </Button>
          </Stack>
        }
      />

      {loadError && (
        <Alert
          severity="error"
          sx={{ mb: 2.5 }}
          action={
            <Button color="inherit" size="small" onClick={loadDepartments}>
              Retry
            </Button>
          }
        >
          {loadError}
        </Alert>
      )}

      {initSummary && (
        <Alert
          severity="success"
          sx={{ mb: 2.5 }}
          onClose={() => setInitSummary(null)}
        >
          <strong>{initSummary.message}</strong>
        </Alert>
      )}

      {loading ? (
        <TableSkeleton rows={6} columns={6} />
      ) : (
        <Paper>
          {departments.length === 0 ? (
            <EmptyState
              icon={<Apartment />}
              title="No departments configured yet"
              description="Click Initialize Default Departments or New Department to configure support teams."
              action={
                <Button variant="contained" startIcon={<Add />} onClick={openCreate}>
                  New Department
                </Button>
              }
            />
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Short Code</TableCell>
                    <TableCell>Name</TableCell>
                    <TableCell>Description</TableCell>
                    <TableCell>Contact Email</TableCell>
                    <TableCell>Contact Number</TableCell>
                    <TableCell>Status</TableCell>
                    <TableCell align="right">Actions</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {departments.map((d) => (
                    <TableRow key={d.id} hover>
                      <TableCell>
                        {d.code ? (
                          <Chip
                            label={d.code}
                            size="small"
                            sx={(theme) => ({
                              bgcolor: alpha(theme.palette.primary.main, 0.1),
                              color: theme.palette.primary.main,
                              border: `1px solid ${alpha(theme.palette.primary.main, 0.22)}`,
                              fontWeight: 600,
                            })}
                          />
                        ) : (
                          '—'
                        )}
                      </TableCell>
                      <TableCell sx={{ fontWeight: 500, whiteSpace: 'nowrap' }}>
                        {d.departmentName}
                      </TableCell>
                      <TableCell sx={{ maxWidth: 320 }}>
                        <Typography variant="body2" color="text.secondary" noWrap>
                          {d.description || '—'}
                        </Typography>
                      </TableCell>
                      <TableCell sx={{ maxWidth: 220 }}>
                        <Typography variant="body2" noWrap>
                          {d.contactEmail || '—'}
                        </Typography>
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        {d.contactNumber || '—'}
                      </TableCell>
                      <TableCell>
                        <StatusChip
                          value={d.active ? 'RESOLVED' : 'CLOSED'}
                          label={d.active ? 'Active' : 'Inactive'}
                        />
                      </TableCell>
                      <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                        <Tooltip title="Edit">
                          <IconButton size="small" onClick={() => openEdit(d)}>
                            <Edit fontSize="small" />
                          </IconButton>
                        </Tooltip>
                        <Tooltip title="Delete">
                          <IconButton
                            size="small"
                            color="error"
                            onClick={() => setDeleteTarget(d)}
                          >
                            <Delete fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Paper>
      )}

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>{editingDept ? 'Edit Department' : 'Create Department'}</DialogTitle>
        <Box component="form" onSubmit={handleSave}>
          <DialogContent>
            <Stack spacing={2}>
              <TextField
                label="Short Code"
                size="small"
                fullWidth
                placeholder="e.g. EXAM, IT, FIN"
                helperText="Unique uppercase short code used for AI and routing identification"
                value={form.code}
                onChange={(e) =>
                  setForm((p) => ({ ...p, code: e.target.value.toUpperCase() }))
                }
              />
              <TextField
                label="Department Name"
                size="small"
                fullWidth
                required
                value={form.departmentName}
                onChange={(e) =>
                  setForm((p) => ({ ...p, departmentName: e.target.value }))
                }
              />
              <TextField
                label="Description"
                size="small"
                fullWidth
                multiline
                rows={2}
                value={form.description}
                onChange={(e) =>
                  setForm((p) => ({ ...p, description: e.target.value }))
                }
              />
              <TextField
                label="Contact Email"
                type="email"
                size="small"
                fullWidth
                value={form.contactEmail}
                onChange={(e) =>
                  setForm((p) => ({ ...p, contactEmail: e.target.value }))
                }
              />
              <TextField
                label="Contact Number"
                size="small"
                fullWidth
                value={form.contactNumber}
                onChange={(e) =>
                  setForm((p) => ({ ...p, contactNumber: e.target.value }))
                }
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={form.active}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, active: e.target.checked }))
                    }
                  />
                }
                label="Active"
              />
            </Stack>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2.5, gap: 1 }}>
            <Button onClick={() => setDialogOpen(false)} variant="outlined" color="inherit">
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={saving}>
              {saving ? 'Saving...' : 'Save'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>

      <ConfirmDialog
        open={initConfirmOpen}
        title="Initialize Default Departments"
        message="Create all 10 predefined university departments (EXAM, ACAD, FIN, IT, SW, ADMIN, LIB, HOSTEL, PLAC, TRANS)? Any departments that already exist will be preserved without overwriting."
        confirmLabel="Initialize"
        confirmColor="primary"
        loading={initializingDefaults}
        onClose={() => setInitConfirmOpen(false)}
        onConfirm={handleInitializeDefaults}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete Department"
        message={`Delete department "${deleteTarget?.departmentName}"?`}
        confirmLabel="Delete"
        loading={saving}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleDelete}
      />
    </Box>
  );
}
