import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Divider,
  FormControl,
  Grid,
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { alpha } from '@mui/material/styles';
import { AutoFixHigh, SmartToy } from '@mui/icons-material';
import { motion, useReducedMotion } from 'motion/react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import { aiService, requestService, studentService } from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import {
  formatLabel,
  REQUEST_CATEGORIES,
  SEVERITY_LEVELS,
} from '../../constants';
import { DetailSkeleton } from '../../components/LoadingSkeleton';
import DartSendButton from '../../components/DartSendButton';
import PageHeader from '../../components/PageHeader';
import StatusChip from '../../components/StatusChip';

function PaperPlaneSvg({ size = 18 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M22 2 11 13" />
      <path d="M22 2 15 22 11 13 2 9 22 2Z" />
    </svg>
  );
}

export default function SubmitRequestPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const { showToast } = useToast();
  const shouldReduceMotion = useReducedMotion();
  const navTimerRef = useRef(null);

  const [loadingProfile, setLoadingProfile] = useState(true);
  const [studentProfile, setStudentProfile] = useState(null);
  const [profileError, setProfileError] = useState('');
  const [profileForm, setProfileForm] = useState({
    studentId: '',
    course: '',
    department: '',
    year: 1,
    section: '',
  });

  const [form, setForm] = useState({
    title: '',
    description: '',
    category: 'ACADEMIC',
    priority: 'MEDIUM',
    urgency: 'MEDIUM',
    aiSummary: '',
  });

  const [aiAnalysis, setAiAnalysis] = useState(null);
  const [aiUnavailableMessage, setAiUnavailableMessage] = useState('');
  const [aiOnline, setAiOnline] = useState(true);
  const [analyzing, setAnalyzing] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [sendPhase, setSendPhase] = useState('idle');
  const sentTimerRef = useRef(null);

  const todayStamp = useMemo(
    () =>
      new Date()
        .toLocaleDateString('en-US', {
          month: 'short',
          day: 'numeric',
          year: 'numeric',
        })
        .toUpperCase(),
    []
  );

  useEffect(
    () => () => {
      if (navTimerRef.current) {
        clearTimeout(navTimerRef.current);
      }
      if (sentTimerRef.current) {
        clearTimeout(sentTimerRef.current);
      }
    },
    []
  );

  const isProfileComplete = Boolean(
    studentProfile?.id &&
      studentProfile?.studentId?.trim() &&
      studentProfile?.course?.trim()
  );

  const loadStudentProfile = useCallback(async () => {
    if (!user?.id) {
      setLoadingProfile(false);
      return;
    }
    setLoadingProfile(true);
    setProfileError('');
    try {
      const profile = await studentService.getMyProfile();
      setStudentProfile(profile);
      if (profile) {
        setProfileForm({
          studentId: profile.studentId || '',
          course: profile.course || '',
          department: profile.department || '',
          year: profile.year ?? 1,
          section: profile.section || '',
        });
      }
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to verify student profile.'), 'error');
    } finally {
      setLoadingProfile(false);
    }
  }, [user?.id, showToast]);

  useEffect(() => {
    loadStudentProfile();
  }, [loadStudentProfile]);

  useEffect(() => {
    let active = true;
    aiService
      .checkHealth()
      .then((res) => {
        if (active) {
          const ok = res?.status === 'ok' && Boolean(res?.gemini_configured);
          setAiOnline(ok);
        }
      })
      .catch(() => {
        if (active) setAiOnline(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const handleCreateProfile = async (e) => {
    e.preventDefault();
    if (submitting) return;
    setProfileError('');

    const trimmedStudentId = profileForm.studentId.trim();
    const trimmedCourse = profileForm.course.trim();
    const parsedYear = Number(profileForm.year);

    if (!trimmedStudentId || !trimmedCourse) {
      const msg = 'Student ID and Course are required.';
      setProfileError(msg);
      showToast(msg, 'warning');
      return;
    }
    if (!Number.isInteger(parsedYear) || parsedYear < 1 || parsedYear > 6) {
      const msg = 'Year must be a whole number between 1 and 6.';
      setProfileError(msg);
      showToast(msg, 'warning');
      return;
    }

    const payload = {
      studentId: trimmedStudentId,
      course: trimmedCourse,
      department: profileForm.department.trim(),
      year: parsedYear,
      section: profileForm.section.trim(),
    };

    setSubmitting(true);
    try {
      const saved = studentProfile?.id
        ? await studentService.updateMyProfile(payload)
        : await studentService.createMyProfile(payload);
      setStudentProfile(saved);
      setProfileForm({
        studentId: saved.studentId || trimmedStudentId,
        course: saved.course || trimmedCourse,
        department: saved.department || '',
        year: saved.year ?? parsedYear,
        section: saved.section || '',
      });
      showToast('Student profile saved.', 'success');
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to save student profile.');
      setProfileError(msg);
      showToast(msg, 'error');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAnalyzeWithAI = async () => {
    if (!form.description.trim()) {
      showToast('Enter a request description before running AI analysis.', 'warning');
      return;
    }
    setAnalyzing(true);
    setAiUnavailableMessage('');
    try {
      const result = await aiService.analyze({
        requestText: form.description.trim(),
        title: form.title.trim() || undefined,
      });
      setAiAnalysis(result);
      setAiOnline(true);
      setForm((prev) => ({
        ...prev,
        category: REQUEST_CATEGORIES.includes(result.category)
          ? result.category
          : prev.category,
        priority: SEVERITY_LEVELS.includes(result.priority)
          ? result.priority
          : prev.priority,
        urgency: SEVERITY_LEVELS.includes(result.urgency)
          ? result.urgency
          : prev.urgency,
        aiSummary: result.summary || prev.aiSummary,
      }));
      showToast('AI analysis applied to form fields.', 'success');
    } catch (err) {
      const msg = extractErrorMessage(err, 'AI analysis is currently unavailable.');
      setAiUnavailableMessage(
        'AI assistant is currently offline. You can choose your category, priority, and urgency manually and submit your request.'
      );
      setAiOnline(false);
      showToast(msg, 'error');
    } finally {
      setAnalyzing(false);
    }
  };

  const handleSubmitRequest = async (e) => {
    e.preventDefault();
    if (!form.title.trim() || !form.description.trim()) {
      showToast('Title and description are required.', 'warning');
      return;
    }
    setSubmitting(true);
    setSendPhase('sending');
    try {
      const created = await requestService.create({
        title: form.title.trim(),
        description: form.description.trim(),
        category: form.category,
        priority: form.priority,
        urgency: form.urgency,
        aiSummary: form.aiSummary || null,
        status: 'SUBMITTED',
      });
      showToast(`Support request #${created.id} submitted.`, 'success');
      if (shouldReduceMotion) {
        setSendPhase('sent');
        navigate(`/student/requests/${created.id}`);
      } else {
        setSendPhase('flying');
        sentTimerRef.current = setTimeout(() => {
          setSendPhase('sent');
        }, 560);
        navTimerRef.current = setTimeout(() => {
          navigate(`/student/requests/${created.id}`);
        }, 1250);
      }
    } catch (err) {
      setSubmitting(false);
      setSendPhase('idle');
      showToast(extractErrorMessage(err, 'Failed to submit support request.'), 'error');
    }
  };

  if (loadingProfile) {
    return <DetailSkeleton />;
  }

  return (
    <Box>
      <PageHeader
        title="Submit Support Request"
        subtitle="Describe your issue and optionally run AI classification before submitting"
      />

      {!isProfileComplete ? (
        <Paper sx={{ p: 3, maxWidth: 680 }}>
          <Typography variant="h6" gutterBottom>
            Complete Student Profile First
          </Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            A student record is required to link support requests to your enrollment.
          </Typography>
          {profileError && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {profileError}
            </Alert>
          )}
          <Box component="form" onSubmit={handleCreateProfile}>
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="Student ID"
                  size="small"
                  fullWidth
                  required
                  value={profileForm.studentId}
                  onChange={(e) =>
                    setProfileForm((p) => ({ ...p, studentId: e.target.value }))
                  }
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="Course"
                  size="small"
                  fullWidth
                  required
                  value={profileForm.course}
                  onChange={(e) =>
                    setProfileForm((p) => ({ ...p, course: e.target.value }))
                  }
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="Academic Department"
                  size="small"
                  fullWidth
                  value={profileForm.department}
                  onChange={(e) =>
                    setProfileForm((p) => ({ ...p, department: e.target.value }))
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
                  value={profileForm.year}
                  onChange={(e) =>
                    setProfileForm((p) => ({ ...p, year: e.target.value }))
                  }
                />
              </Grid>
              <Grid size={{ xs: 6, sm: 3 }}>
                <TextField
                  label="Section"
                  size="small"
                  fullWidth
                  value={profileForm.section}
                  onChange={(e) =>
                    setProfileForm((p) => ({ ...p, section: e.target.value }))
                  }
                />
              </Grid>
            </Grid>
            <Button
              type="submit"
              variant="contained"
              disabled={submitting}
              sx={{ mt: 2.5 }}
            >
              {submitting ? 'Saving...' : 'Save Student Profile'}
            </Button>
          </Box>
        </Paper>
      ) : (
        <Grid container spacing={3}>
          <Grid size={{ xs: 12, md: 7.5 }}>
            <Box
              component={motion.div}
              initial={shouldReduceMotion ? false : { opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.25, ease: [0.22, 1, 0.36, 1] }}
            >
              <Paper
                elevation={2}
                sx={(theme) => ({
                  position: 'relative',
                  p: { xs: 2.5, sm: 4 },
                  borderRadius: 2.5,
                  border: `1px solid ${theme.palette.divider}`,
                  backgroundColor: theme.palette.background.paper,
                  backgroundImage: `repeating-linear-gradient(to bottom, transparent 0px, transparent 31px, ${alpha(
                    theme.palette.divider,
                    0.75
                  )} 31px, ${alpha(theme.palette.divider, 0.75)} 32px)`,
                  backgroundPosition: '0 18px',
                  boxShadow: theme.shadows[2],
                  overflow: 'visible',
                  '&::before': {
                    content: '""',
                    position: 'absolute',
                    top: 0,
                    bottom: 0,
                    left: { xs: 14, sm: 24 },
                    width: '1.5px',
                    bgcolor: alpha(theme.palette.primary.main, 0.14),
                    pointerEvents: 'none',
                  },
                })}
              >
                {/* Stationery Letterhead + Tilted Campus Stamp */}
                <Box
                  sx={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'flex-start',
                    gap: 2,
                    mb: 2.5,
                    pl: { xs: 1, sm: 1.5 },
                  }}
                >
                  <Box sx={{ minWidth: 0 }}>
                    <Typography
                      variant="caption"
                      sx={{
                        display: 'block',
                        fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace',
                        letterSpacing: '0.09em',
                        color: 'text.secondary',
                        fontWeight: 600,
                      }}
                    >
                      TO ·{' '}
                      {(
                        aiAnalysis?.suggested_department ||
                        aiAnalysis?.recommendedDepartment ||
                        'RESOLVE360 SUPPORT DESK'
                      ).toUpperCase()}
                    </Typography>
                    <Typography
                      variant="caption"
                      sx={{
                        display: 'block',
                        fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace',
                        letterSpacing: '0.09em',
                        color: 'text.secondary',
                        mt: 0.25,
                      }}
                    >
                      {todayStamp}
                    </Typography>
                  </Box>

                  {/* Tilted Resolve360 Stamp (uses primary cobalt / teal AI accent) */}
                  <Box
                    aria-hidden="true"
                    sx={(theme) => ({
                      flexShrink: 0,
                      p: 0.6,
                      bgcolor: theme.palette.background.paper,
                      border: `1px solid ${theme.palette.divider}`,
                      borderRadius: 1,
                      boxShadow: theme.shadows[2],
                      transform: 'rotate(4deg)',
                      transition: 'transform 200ms ease',
                      pointerEvents: 'none',
                    })}
                  >
                    <Box
                      sx={(theme) => ({
                        width: 72,
                        height: 76,
                        borderRadius: 0.75,
                        bgcolor: aiAnalysis
                          ? theme.palette.secondary.main
                          : theme.palette.primary.main,
                        color: theme.palette.common.white,
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                        gap: 0.75,
                        border: `1px dashed ${alpha(theme.palette.common.white, 0.45)}`,
                      })}
                    >
                      <PaperPlaneSvg size={22} />
                      <Typography
                        variant="caption"
                        sx={{
                          fontSize: '0.6rem',
                          fontWeight: 700,
                          letterSpacing: '0.08em',
                          color: 'inherit',
                          lineHeight: 1,
                        }}
                      >
                        {aiAnalysis ? 'AI TRIAGED' : 'AIR MAIL'}
                      </Typography>
                    </Box>
                  </Box>
                </Box>

                <Box
                  component="form"
                  onSubmit={handleSubmitRequest}
                  sx={{ pl: { xs: 1, sm: 1.5 } }}
                >
                  <Typography
                    variant="h4"
                    sx={{
                      mb: 2,
                      color: 'text.primary',
                      fontWeight: 600,
                      letterSpacing: '-0.02em',
                    }}
                  >
                    Dear Support Desk,
                  </Typography>

                  <Stack spacing={2.5}>
                    <TextField
                      variant="standard"
                      label="Title"
                      fullWidth
                      required
                      value={form.title}
                      onChange={(e) =>
                        setForm((p) => ({ ...p, title: e.target.value }))
                      }
                      placeholder="e.g., Unable to download examination hall ticket"
                      sx={{
                        '& .MuiInputBase-input': {
                          fontSize: '1.05rem',
                          fontWeight: 600,
                          py: 0.75,
                        },
                      }}
                    />

                    <TextField
                      variant="standard"
                      label="Description"
                      fullWidth
                      required
                      multiline
                      rows={5}
                      value={form.description}
                      onChange={(e) =>
                        setForm((p) => ({ ...p, description: e.target.value }))
                      }
                      placeholder="Write everything clearly — what happened, when it started, and any error details..."
                      sx={{
                        '& .MuiInputBase-input': {
                          lineHeight: '32px',
                          fontSize: '1rem',
                        },
                      }}
                    />

                    {/* Highlighted AI Triage Action Strip */}
                    <Box
                      sx={(theme) => ({
                        p: 2,
                        borderRadius: 1.5,
                        bgcolor: alpha(theme.palette.secondary.main, 0.08),
                        border: `1px solid ${alpha(theme.palette.secondary.main, 0.28)}`,
                        display: 'flex',
                        flexDirection: { xs: 'column', sm: 'row' },
                        alignItems: { xs: 'flex-start', sm: 'center' },
                        justifyContent: 'space-between',
                        gap: 1.5,
                      })}
                    >
                      <Box sx={{ minWidth: 0 }}>
                        <Typography variant="subtitle2" color="secondary.dark">
                          Smart AI Classification
                        </Typography>
                        <Typography variant="caption" color="text.secondary">
                          Auto-fill category, priority, urgency, and suggested department from your letter.
                        </Typography>
                      </Box>
                      <Button
                        variant="contained"
                        color="secondary"
                        startIcon={
                          analyzing ? (
                            <CircularProgress size={16} color="inherit" />
                          ) : (
                            <AutoFixHigh />
                          )
                        }
                        onClick={handleAnalyzeWithAI}
                        disabled={analyzing || submitting}
                        sx={{ flexShrink: 0 }}
                      >
                        {analyzing ? 'Analyzing with Gemini AI...' : 'Analyze with AI'}
                      </Button>
                    </Box>

                    <Grid container spacing={2}>
                      <Grid size={{ xs: 12, sm: 4 }}>
                        <FormControl size="small" fullWidth>
                          <InputLabel>Category</InputLabel>
                          <Select
                            label="Category"
                            value={form.category}
                            onChange={(e) =>
                              setForm((p) => ({ ...p, category: e.target.value }))
                            }
                          >
                            {REQUEST_CATEGORIES.map((c) => (
                              <MenuItem key={c} value={c}>
                                {formatLabel(c)}
                              </MenuItem>
                            ))}
                          </Select>
                        </FormControl>
                      </Grid>
                      <Grid size={{ xs: 12, sm: 4 }}>
                        <FormControl size="small" fullWidth>
                          <InputLabel>Priority</InputLabel>
                          <Select
                            label="Priority"
                            value={form.priority}
                            onChange={(e) =>
                              setForm((p) => ({ ...p, priority: e.target.value }))
                            }
                          >
                            {SEVERITY_LEVELS.map((s) => (
                              <MenuItem key={s} value={s}>
                                {formatLabel(s)}
                              </MenuItem>
                            ))}
                          </Select>
                        </FormControl>
                      </Grid>
                      <Grid size={{ xs: 12, sm: 4 }}>
                        <FormControl size="small" fullWidth>
                          <InputLabel>Urgency</InputLabel>
                          <Select
                            label="Urgency"
                            value={form.urgency}
                            onChange={(e) =>
                              setForm((p) => ({ ...p, urgency: e.target.value }))
                            }
                          >
                            {SEVERITY_LEVELS.map((s) => (
                              <MenuItem key={s} value={s}>
                                {formatLabel(s)}
                              </MenuItem>
                            ))}
                          </Select>
                        </FormControl>
                      </Grid>
                    </Grid>

                    {/* Letter Signature Line + Fold & Send Action */}
                    <Box
                      sx={{
                        pt: 1.5,
                        display: 'flex',
                        flexDirection: { xs: 'column', sm: 'row' },
                        justifyContent: 'space-between',
                        alignItems: { xs: 'stretch', sm: 'flex-end' },
                        gap: 2,
                      }}
                    >
                      <Box
                        sx={{
                          display: 'flex',
                          flexWrap: 'wrap',
                          gap: 2.5,
                          flexGrow: 1,
                          minWidth: 0,
                        }}
                      >
                        <Box
                          sx={(theme) => ({
                            pb: 0.5,
                            minWidth: 140,
                            borderBottom: `1px dashed ${alpha(
                              theme.palette.text.secondary,
                              0.4
                            )}`,
                          })}
                        >
                          <Typography variant="caption" color="text.secondary" noWrap>
                            {user?.name || studentProfile?.name || 'Student'}
                          </Typography>
                        </Box>
                        <Box
                          sx={(theme) => ({
                            pb: 0.5,
                            minWidth: 160,
                            borderBottom: `1px dashed ${alpha(
                              theme.palette.text.secondary,
                              0.4
                            )}`,
                          })}
                        >
                          <Typography variant="caption" color="text.secondary" noWrap>
                            {user?.email || studentProfile?.studentId || 'Campus Account'}
                          </Typography>
                        </Box>
                      </Box>

                      <Box sx={{ display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: 1.25 }}>
                        <Button
                          variant="outlined"
                          onClick={() => navigate('/student/requests')}
                          disabled={submitting}
                        >
                          Cancel
                        </Button>
                        <DartSendButton
                          phase={sendPhase}
                          label="Fold & send"
                          sendingLabel="Sending..."
                          sentLabel="Sent"
                          disabled={submitting}
                        />
                      </Box>
                    </Box>
                  </Stack>
                </Box>
              </Paper>
            </Box>
          </Grid>

          <Grid size={{ xs: 12, md: 4.5 }}>
            <Paper
              sx={(theme) => ({
                p: 3,
                borderColor: aiAnalysis
                  ? alpha(theme.palette.secondary.main, 0.35)
                  : theme.palette.divider,
                bgcolor: aiAnalysis
                  ? alpha(theme.palette.secondary.main, 0.025)
                  : theme.palette.background.paper,
              })}
            >
              <Stack
                direction="row"
                spacing={1}
                sx={{
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  mb: 1.5,
                }}
              >
                <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                  <SmartToy fontSize="small" color="secondary" />
                  <Typography variant="h6">AI Classification Preview</Typography>
                </Stack>
                <Chip
                  size="small"
                  label={aiOnline ? 'Ready' : 'Offline'}
                  sx={(theme) => ({
                    bgcolor: alpha(
                      aiOnline
                        ? theme.palette.secondary.main
                        : theme.palette.text.secondary,
                      0.1
                    ),
                    color: aiOnline
                      ? theme.palette.secondary.main
                      : theme.palette.text.secondary,
                  })}
                />
              </Stack>

              <Divider sx={{ mb: 2 }} />

              {!aiOnline && !aiAnalysis && (
                <Alert severity="info" sx={{ mb: 2 }}>
                  AI assistant is currently offline. You can still select fields manually and submit your request normally.
                </Alert>
              )}

              {aiUnavailableMessage && (
                <Alert severity="warning" sx={{ mb: 2 }}>
                  {aiUnavailableMessage}
                </Alert>
              )}

              {analyzing ? (
                <Stack spacing={1.5} sx={{ alignItems: 'center', py: 4 }}>
                  <CircularProgress color="secondary" size={28} />
                  <Typography variant="body2" color="text.secondary">
                    Analyzing your request with Gemini AI...
                  </Typography>
                </Stack>
              ) : aiAnalysis ? (
                <Stack spacing={1.75}>
                  <Alert severity="info">
                    Suggested Department:{' '}
                    <strong>
                      {aiAnalysis.suggested_department ||
                        aiAnalysis.recommendedDepartment ||
                        'General Support'}
                    </strong>
                  </Alert>

                  <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', gap: 0.75 }}>
                    <StatusChip
                      value={aiAnalysis.category}
                      label={formatLabel(aiAnalysis.category)}
                    />
                    <StatusChip value={aiAnalysis.priority} />
                    <StatusChip value={aiAnalysis.urgency} />
                  </Stack>

                  <Box>
                    <Typography variant="caption" color="text.secondary">
                      Summary
                    </Typography>
                    <Typography variant="body2">{aiAnalysis.summary}</Typography>
                  </Box>
                </Stack>
              ) : (
                <Typography variant="body2" color="text.secondary" sx={{ lineHeight: 1.6 }}>
                  Enter your issue description and click{' '}
                  <strong>Analyze with AI</strong> to automatically classify category,
                  priority, urgency, and recommended campus department.
                </Typography>
              )}
            </Paper>
          </Grid>
        </Grid>
      )}
    </Box>
  );
}
