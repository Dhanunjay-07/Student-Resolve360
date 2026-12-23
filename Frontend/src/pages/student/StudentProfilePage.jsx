import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Grid,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { studentService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import { DetailSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';

export default function StudentProfilePage() {
  const { user } = useAuth();
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [existingId, setExistingId] = useState(null);
  const [form, setForm] = useState({
    studentId: '',
    course: '',
    department: '',
    year: 1,
    section: '',
  });

  const loadProfile = useCallback(async () => {
    if (!user?.id) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    try {
      const matched = await studentService.getMyProfile();
      if (matched) {
        setExistingId(matched.id);
        setForm({
          studentId: matched.studentId || '',
          course: matched.course || '',
          department: matched.department || '',
          year: matched.year ?? 1,
          section: matched.section || '',
        });
      } else {
        setExistingId(null);
      }
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load profile.');
      setError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [user?.id, showToast]);

  useEffect(() => {
    loadProfile();
  }, [loadProfile]);

  const handleSave = async (e) => {
    e.preventDefault();
    if (saving) return;
    setError('');

    const trimmedStudentId = form.studentId.trim();
    const trimmedCourse = form.course.trim();
    const parsedYear = Number(form.year);

    if (!trimmedStudentId || !trimmedCourse) {
      const msg = 'Student ID and Course are required.';
      setError(msg);
      showToast(msg, 'warning');
      return;
    }
    if (!Number.isInteger(parsedYear) || parsedYear < 1 || parsedYear > 6) {
      const msg = 'Year must be a whole number between 1 and 6.';
      setError(msg);
      showToast(msg, 'warning');
      return;
    }

    setSaving(true);
    const payload = {
      studentId: trimmedStudentId,
      course: trimmedCourse,
      department: form.department.trim(),
      year: parsedYear,
      section: form.section.trim(),
    };
    try {
      const saved = existingId
        ? await studentService.updateMyProfile(payload)
        : await studentService.createMyProfile(payload);
      setExistingId(saved.id);
      setForm({
        studentId: saved.studentId || trimmedStudentId,
        course: saved.course || trimmedCourse,
        department: saved.department || '',
        year: saved.year ?? parsedYear,
        section: saved.section || '',
      });
      showToast('Student profile saved.', 'success');
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to save student profile.');
      setError(msg);
      showToast(msg, 'error');
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <DetailSkeleton />;
  }

  return (
    <Box>
      <PageHeader
        title="Student Profile"
        subtitle="Manage your enrollment information linked to support requests"
      />

      <Grid container spacing={3}>
        <Grid size={{ xs: 12, md: 5 }}>
          <Paper sx={{ p: 3 }}>
            <Typography variant="h6" gutterBottom>
              Account Information
            </Typography>
            <Stack spacing={1.75} sx={{ mt: 1.5 }}>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Name
                </Typography>
                <Typography variant="body1" fontWeight={500} sx={{ overflowWrap: 'anywhere' }}>
                  {user?.name || '—'}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Email
                </Typography>
                <Typography variant="body1" fontWeight={500} sx={{ overflowWrap: 'anywhere' }}>
                  {user?.email || '—'}
                </Typography>
              </Box>
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Phone
                </Typography>
                <Typography variant="body1" fontWeight={500}>
                  {user?.phone || '—'}
                </Typography>
              </Box>
            </Stack>
          </Paper>
        </Grid>

        <Grid size={{ xs: 12, md: 7 }}>
          <Paper sx={{ p: 3 }}>
            <Typography variant="h6" gutterBottom>
              Enrollment Details
            </Typography>
            {error && (
              <Alert severity="error" sx={{ mb: 2 }}>
                {error}
              </Alert>
            )}
            <Box component="form" onSubmit={handleSave}>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    label="Student ID"
                    size="small"
                    fullWidth
                    required
                    value={form.studentId}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, studentId: e.target.value }))
                    }
                  />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    label="Course"
                    size="small"
                    fullWidth
                    required
                    value={form.course}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, course: e.target.value }))
                    }
                  />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    label="Department"
                    size="small"
                    fullWidth
                    value={form.department}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, department: e.target.value }))
                    }
                  />
                </Grid>
                <Grid size={{ xs: 6, sm: 3 }}>
                  <TextField
                    label="Year"
                    type="number"
                    size="small"
                    fullWidth
                    slotProps={{ htmlInput: { min: 1, max: 6 } }}
                    value={form.year}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, year: e.target.value }))
                    }
                  />
                </Grid>
                <Grid size={{ xs: 6, sm: 3 }}>
                  <TextField
                    label="Section"
                    size="small"
                    fullWidth
                    value={form.section}
                    onChange={(e) =>
                      setForm((p) => ({ ...p, section: e.target.value }))
                    }
                  />
                </Grid>
              </Grid>
              <Button
                type="submit"
                variant="contained"
                disabled={saving}
                sx={{ mt: 2.5 }}
              >
                {saving ? 'Saving...' : existingId ? 'Update Profile' : 'Create Profile'}
              </Button>
            </Box>
          </Paper>
        </Grid>
      </Grid>
    </Box>
  );
}
