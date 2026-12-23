import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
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
import { alpha } from '@mui/material/styles';
import {
  AccountTreeOutlined,
  Add,
  Check,
  FactCheck,
  FormatListBulleted,
  Replay,
  ViewInAr,
} from '@mui/icons-material';
import { motion, useReducedMotion } from 'motion/react';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import {
  departmentService,
  requestService,
  staffService,
  taskService,
} from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import { formatDateTime, formatLabel, ROLES } from '../../constants';
import EmptyState from '../../components/EmptyState';
import { TableSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';
import StatusChip from '../../components/StatusChip';

function IsometricStageCube({ status, isHighlighted }) {
  const st = String(status || '').toUpperCase();
  const palette =
    st === 'BLOCKED'
      ? { top: '#FDE8E8', left: '#F3BCBC', right: '#DE8E8E', glyph: '#9B1C1C' }
      : st === 'IN_PROGRESS'
      ? { top: '#C7E8D4', left: '#92CEAC', right: '#5FA67F', glyph: '#14532D' }
      : st === 'COMPLETED'
      ? { top: '#B5DFC5', left: '#82BF9C', right: '#4D956D', glyph: '#14532D' }
      : { top: '#E5ECE7', left: '#CAD8CE', right: '#A7BCB0', glyph: '#374151' };

  return (
    <Box
      sx={{
        position: 'relative',
        width: 72,
        height: 68,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        filter: isHighlighted
          ? 'drop-shadow(0 0 14px rgba(31, 122, 76, 0.35))'
          : 'drop-shadow(0 6px 10px rgba(17, 24, 39, 0.08))',
        transition: 'filter 220ms ease, transform 220ms ease',
      }}
    >
      <svg width="72" height="68" viewBox="0 0 72 68" fill="none" aria-hidden="true">
        {/* Top isometric face */}
        <polygon points="36,6 64,20 36,34 8,20" fill={palette.top} />
        {/* Left isometric face */}
        <polygon points="8,20 36,34 36,62 8,48" fill={palette.left} />
        {/* Right isometric face */}
        <polygon points="64,20 36,34 36,62 64,48" fill={palette.right} />
        {/* Subtle edge highlight */}
        <polyline
          points="8,20 36,34 64,20"
          stroke="rgba(255,255,255,0.75)"
          strokeWidth="1.2"
          fill="none"
        />
        <line
          x1="36"
          y1="34"
          x2="36"
          y2="62"
          stroke="rgba(255,255,255,0.5)"
          strokeWidth="1"
        />
        {/* Stage glyph on top face */}
        {st === 'COMPLETED' ? (
          <path
            d="M31 20.5 L34.5 23.5 L42 17"
            stroke={palette.glyph}
            strokeWidth="2.1"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        ) : st === 'BLOCKED' ? (
          <path
            d="M32 17 L40 23 M40 17 L32 23"
            stroke={palette.glyph}
            strokeWidth="2"
            strokeLinecap="round"
          />
        ) : (
          <circle
            cx="36"
            cy="20"
            r="4.2"
            stroke={palette.glyph}
            strokeWidth="1.8"
            fill={st === 'IN_PROGRESS' ? palette.glyph : 'none'}
          />
        )}
      </svg>
    </Box>
  );
}

export default function TasksWorkflowPage() {
  const { role } = useAuth();
  const { showToast } = useToast();
  const isAdmin = role === ROLES.ADMIN;
  const shouldReduceMotion = useReducedMotion();
  const replayTimerRef = useRef(null);

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [tasks, setTasks] = useState([]);
  const [requests, setRequests] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [staffList, setStaffList] = useState([]);

  const [viewMode, setViewMode] = useState('3d');
  const [requestFilter, setRequestFilter] = useState('ALL');
  const [selectedTaskId, setSelectedTaskId] = useState(null);
  const [replayStep, setReplayStep] = useState(-1);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({
    requestId: '',
    departmentId: '',
    staffId: '',
    title: '',
    description: '',
    dependsOnTaskId: '',
  });

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const taskData = await taskService.getAll();
      setTasks(Array.isArray(taskData) ? taskData : []);

      if (isAdmin) {
        const [reqs, depts, staff] = await Promise.all([
          requestService.getAll(),
          departmentService.getAll(),
          staffService.getAll(),
        ]);
        setRequests(Array.isArray(reqs) ? reqs : []);
        setDepartments(Array.isArray(depts) ? depts : []);
        setStaffList(Array.isArray(staff) ? staff : []);
      }
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load tasks.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [isAdmin, showToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  useEffect(
    () => () => {
      if (replayTimerRef.current) clearInterval(replayTimerRef.current);
    },
    []
  );

  const filteredTasks = useMemo(() => {
    if (requestFilter === 'ALL') return tasks;
    return tasks.filter(
      (t) => String(t.supportRequest?.id || t.requestId || '') === String(requestFilter)
    );
  }, [tasks, requestFilter]);

  const pipelineTasks = useMemo(() => filteredTasks.slice(0, 6), [filteredTasks]);

  const requestFilterOptions = useMemo(() => {
    const map = new Map();
    for (const t of tasks) {
      const id = t.supportRequest?.id || t.requestId;
      if (id && !map.has(String(id))) {
        map.set(
          String(id),
          t.supportRequest?.ticketCode || t.requestTicketCode || `#${id}`
        );
      }
    }
    return Array.from(map.entries());
  }, [tasks]);

  const pipelineSummary = useMemo(() => {
    const total = filteredTasks.length;
    const completed = filteredTasks.filter((t) => t.status === 'COMPLETED').length;
    const active = filteredTasks.filter((t) => t.status === 'IN_PROGRESS').length;
    const blocked = filteredTasks.filter((t) => t.status === 'BLOCKED').length;
    const overallStatus =
      total === 0
        ? 'Idle'
        : blocked > 0
        ? 'Attention'
        : completed === total
        ? 'Passed'
        : active > 0
        ? 'Running'
        : 'Queued';
    return { total, completed, active, blocked, overallStatus };
  }, [filteredTasks]);

  const activeStageTask = useMemo(() => {
    if (pipelineTasks.length === 0) return null;
    return (
      pipelineTasks.find((t) => t.id === selectedTaskId) ||
      pipelineTasks[Math.min(Math.max(replayStep, 0), pipelineTasks.length - 1)] ||
      pipelineTasks[0]
    );
  }, [pipelineTasks, selectedTaskId, replayStep]);

  const handleReplay = useCallback(() => {
    if (replayTimerRef.current) clearInterval(replayTimerRef.current);
    if (pipelineTasks.length === 0 || shouldReduceMotion) {
      setReplayStep(-1);
      return;
    }
    let idx = 0;
    setReplayStep(0);
    setSelectedTaskId(pipelineTasks[0].id);
    replayTimerRef.current = setInterval(() => {
      idx += 1;
      if (idx >= pipelineTasks.length) {
        clearInterval(replayTimerRef.current);
        replayTimerRef.current = null;
        setReplayStep(-1);
      } else {
        setReplayStep(idx);
        setSelectedTaskId(pipelineTasks[idx].id);
      }
    }, 520);
  }, [pipelineTasks, shouldReduceMotion]);

  const handleWorkflow = async (taskId, action) => {
    try {
      let updated;
      if (action === 'start') {
        const canProceed = await taskService.canProceed(taskId);
        if (!canProceed) {
          showToast('Dependency task must be completed before starting.', 'warning');
          return;
        }
        updated = await taskService.start(taskId);
      } else if (action === 'complete') {
        updated = await taskService.complete(taskId);
      } else {
        updated = await taskService.block(taskId);
      }
      setTasks((prev) => prev.map((t) => (t.id === taskId ? updated : t)));
      showToast(`Task #${taskId} updated to ${updated.status}.`, 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, `Failed to ${action} task.`), 'error');
    }
  };

  const handleCreateTask = async (e) => {
    e.preventDefault();
    if (!form.requestId || !form.departmentId || !form.title.trim()) {
      showToast('Request, department, and title are required.', 'warning');
      return;
    }
    setSaving(true);
    try {
      const payload = {
        supportRequest: { id: Number(form.requestId) },
        department: { id: Number(form.departmentId) },
        staff: form.staffId ? { id: Number(form.staffId) } : null,
        title: form.title.trim(),
        description: form.description.trim(),
        dependsOnTaskId: form.dependsOnTaskId
          ? Number(form.dependsOnTaskId)
          : null,
        status: 'PENDING',
      };
      const created = await taskService.create(payload);
      setTasks((prev) => [created, ...prev]);
      setDialogOpen(false);
      setForm({
        requestId: '',
        departmentId: '',
        staffId: '',
        title: '',
        description: '',
        dependsOnTaskId: '',
      });
      showToast(`Task #${created.id} created.`, 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to create task.'), 'error');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Tasks & Workflow"
        subtitle="Execute task transitions and manage cross-department dependencies"
        action={
          isAdmin && (
            <Button
              variant="contained"
              startIcon={<Add />}
              onClick={() => setDialogOpen(true)}
            >
              Create Task
            </Button>
          )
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

      {loading ? (
        <TableSkeleton rows={6} columns={8} />
      ) : tasks.length === 0 ? (
        <Paper>
          <EmptyState
            icon={<FactCheck />}
            title="No workflow tasks found"
            description={
              isAdmin
                ? 'Create a task to coordinate cross-department work on a support request.'
                : 'Tasks assigned to your team will appear here.'
            }
            action={
              isAdmin && (
                <Button
                  variant="contained"
                  startIcon={<Add />}
                  onClick={() => setDialogOpen(true)}
                >
                  Create Task
                </Button>
              )
            }
          />
        </Paper>
      ) : (
        <Stack spacing={3}>
          {/* Animated 3D Pipeline Card */}
          <Paper sx={{ overflow: 'hidden' }}>
            {/* Pipeline Header */}
            <Box
              sx={{
                px: 3,
                py: 2.25,
                display: 'flex',
                flexDirection: { xs: 'column', sm: 'row' },
                justifyContent: 'space-between',
                alignItems: { xs: 'flex-start', sm: 'center' },
                gap: 2,
                borderBottom: 1,
                borderColor: 'divider',
              }}
            >
              <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
                <Box
                  sx={(theme) => ({
                    width: 38,
                    height: 38,
                    borderRadius: 1.5,
                    border: `1px solid ${theme.palette.divider}`,
                    bgcolor: theme.palette.background.subtle,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    color: 'text.primary',
                    flexShrink: 0,
                  })}
                >
                  <AccountTreeOutlined fontSize="small" />
                </Box>
                <Box>
                  <Typography variant="subtitle1" fontWeight={600}>
                    Workflow Pipeline
                  </Typography>
                  <Typography variant="caption" color="text.secondary">
                    Stage progression across tasks and cross-department handoffs.
                  </Typography>
                </Box>
              </Stack>

              <Stack direction="row" spacing={1.25} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                <FormControl size="small" sx={{ minWidth: 165 }}>
                  <Select
                    value={requestFilter}
                    onChange={(e) => {
                      setRequestFilter(e.target.value);
                      setSelectedTaskId(null);
                    }}
                    displayEmpty
                    sx={{ borderRadius: 1.5, fontSize: '0.84rem' }}
                  >
                    <MenuItem value="ALL">All Requests</MenuItem>
                    {requestFilterOptions.map(([id, code]) => (
                      <MenuItem key={id} value={id}>
                        {code}
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>

                <Box
                  sx={(theme) => ({
                    display: 'inline-flex',
                    p: 0.35,
                    borderRadius: 1.5,
                    border: `1px solid ${theme.palette.divider}`,
                    bgcolor: theme.palette.background.subtle,
                  })}
                >
                  <Button
                    size="small"
                    startIcon={<ViewInAr sx={{ fontSize: 16 }} />}
                    onClick={() => setViewMode('3d')}
                    sx={(theme) => ({
                      px: 1.5,
                      py: 0.45,
                      minHeight: 30,
                      borderRadius: 1,
                      fontSize: '0.8rem',
                      bgcolor:
                        viewMode === '3d' ? theme.palette.text.primary : 'transparent',
                      color:
                        viewMode === '3d'
                          ? theme.palette.common.white
                          : theme.palette.text.secondary,
                      '&:hover': {
                        bgcolor:
                          viewMode === '3d'
                            ? theme.palette.text.primary
                            : alpha(theme.palette.primary.main, 0.08),
                      },
                    })}
                  >
                    3D
                  </Button>
                  <Button
                    size="small"
                    startIcon={<FormatListBulleted sx={{ fontSize: 16 }} />}
                    onClick={() => setViewMode('list')}
                    sx={(theme) => ({
                      px: 1.5,
                      py: 0.45,
                      minHeight: 30,
                      borderRadius: 1,
                      fontSize: '0.8rem',
                      bgcolor:
                        viewMode === 'list' ? theme.palette.text.primary : 'transparent',
                      color:
                        viewMode === 'list'
                          ? theme.palette.common.white
                          : theme.palette.text.secondary,
                      '&:hover': {
                        bgcolor:
                          viewMode === 'list'
                            ? theme.palette.text.primary
                            : alpha(theme.palette.primary.main, 0.08),
                      },
                    })}
                  >
                    List
                  </Button>
                </Box>
              </Stack>
            </Box>

            {/* 3 Vertical-Divided Summary Metrics */}
            <Box
              sx={{
                px: 3,
                py: 2.25,
                display: 'grid',
                gridTemplateColumns: { xs: '1fr', sm: 'repeat(3, 1fr)' },
                gap: 2.5,
                borderBottom: 1,
                borderColor: 'divider',
              }}
            >
              <Box>
                <Typography variant="caption" color="text.secondary">
                  Pipeline status
                </Typography>
                <Typography
                  variant="h4"
                  sx={{
                    mt: 0.25,
                    color:
                      pipelineSummary.overallStatus === 'Passed' ||
                      pipelineSummary.overallStatus === 'Running'
                        ? 'primary.main'
                        : pipelineSummary.overallStatus === 'Attention'
                        ? 'error.main'
                        : 'text.primary',
                  }}
                >
                  {pipelineSummary.overallStatus}
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  {pipelineSummary.blocked > 0
                    ? `${pipelineSummary.blocked} blocked stage(s)`
                    : 'Live stage telemetry'}
                </Typography>
              </Box>

              <Box
                sx={(theme) => ({
                  pl: { sm: 2.5 },
                  borderLeft: { sm: `1px solid ${theme.palette.divider}` },
                })}
              >
                <Typography variant="caption" color="text.secondary">
                  Active stages
                </Typography>
                <Typography
                  variant="h4"
                  sx={{ mt: 0.25, fontVariantNumeric: 'tabular-nums' }}
                >
                  {pipelineSummary.active}
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  currently in progress
                </Typography>
              </Box>

              <Box
                sx={(theme) => ({
                  pl: { sm: 2.5 },
                  borderLeft: { sm: `1px solid ${theme.palette.divider}` },
                })}
              >
                <Typography variant="caption" color="text.secondary">
                  Stages passed
                </Typography>
                <Typography
                  variant="h4"
                  sx={{ mt: 0.25, fontVariantNumeric: 'tabular-nums' }}
                >
                  {pipelineSummary.completed}{' '}
                  <Typography
                    component="span"
                    variant="body1"
                    color="text.secondary"
                    fontWeight={500}
                  >
                    / {pipelineSummary.total}
                  </Typography>
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  in this workflow
                </Typography>
              </Box>
            </Box>

            {viewMode === '3d' && (
              <Box sx={{ p: 3 }}>
                {/* Sub-bar with Replay button */}
                <Box
                  sx={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    gap: 1.5,
                    mb: 3,
                  }}
                >
                  <Typography
                    variant="caption"
                    color="text.secondary"
                    sx={{ fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace' }}
                  >
                    workflow · {pipelineTasks.length} stage(s)
                  </Typography>
                  <Button
                    size="small"
                    variant="outlined"
                    color="inherit"
                    startIcon={<Replay sx={{ fontSize: 16 }} />}
                    onClick={handleReplay}
                    sx={{ borderRadius: 1.5, color: 'text.primary' }}
                  >
                    Replay
                  </Button>
                </Box>

                {/* Isometric 3D Green Cubes Pipeline */}
                <Box
                  sx={{
                    display: 'flex',
                    flexWrap: 'wrap',
                    alignItems: 'flex-start',
                    justifyContent: { xs: 'flex-start', md: 'center' },
                    gap: { xs: 2, md: 1 },
                    py: 1.5,
                    mb: 3,
                  }}
                >
                  {pipelineTasks.map((t, idx) => {
                    const isSelected = activeStageTask?.id === t.id;
                    const isReplayingThis = replayStep === idx;
                    const isCompleted = t.status === 'COMPLETED';
                    const isInProgress = t.status === 'IN_PROGRESS';
                    const isBlocked = t.status === 'BLOCKED';
                    return (
                      <Box
                        key={t.id}
                        sx={{ display: 'flex', alignItems: 'center', gap: { xs: 1, md: 1 } }}
                      >
                        <Box
                          component={motion.button}
                          type="button"
                          onClick={() => setSelectedTaskId(t.id)}
                          initial={shouldReduceMotion ? false : { opacity: 0, y: 10 }}
                          animate={
                            shouldReduceMotion
                              ? { opacity: 1 }
                              : isReplayingThis || isInProgress
                              ? { opacity: 1, y: [0, -5, 0] }
                              : { opacity: 1, y: 0 }
                          }
                          transition={
                            isReplayingThis || isInProgress
                              ? { duration: 1.4, repeat: Infinity, ease: 'easeInOut' }
                              : { duration: 0.22, delay: idx * 0.06 }
                          }
                          sx={(theme) => ({
                            appearance: 'none',
                            border: isSelected
                              ? `1px solid ${alpha(theme.palette.primary.main, 0.35)}`
                              : '1px solid transparent',
                            bgcolor: isSelected
                              ? alpha(theme.palette.primary.main, 0.05)
                              : 'transparent',
                            borderRadius: 2,
                            px: 1.5,
                            py: 1,
                            minWidth: 118,
                            maxWidth: 148,
                            cursor: 'pointer',
                            display: 'flex',
                            flexDirection: 'column',
                            alignItems: 'center',
                            textAlign: 'center',
                            transition: 'background-color 150ms ease, border-color 150ms ease',
                            '&:hover': {
                              bgcolor: alpha(theme.palette.primary.main, 0.04),
                            },
                          })}
                        >
                          <IsometricStageCube
                            status={t.status}
                            isHighlighted={isSelected || isReplayingThis}
                          />
                          <Typography
                            variant="body2"
                            fontWeight={600}
                            noWrap
                            sx={{ mt: 0.75, maxWidth: '100%', color: 'text.primary' }}
                          >
                            {t.title}
                          </Typography>
                          <Stack
                            direction="row"
                            spacing={0.5}
                            sx={{ alignItems: 'center', mt: 0.25 }}
                          >
                            {isCompleted && (
                              <Check sx={{ fontSize: 13, color: 'primary.main' }} />
                            )}
                            <Typography
                              variant="caption"
                              sx={{
                                color: isBlocked
                                  ? 'error.main'
                                  : isCompleted || isInProgress
                                  ? 'primary.main'
                                  : 'text.secondary',
                                fontWeight: 500,
                              }}
                            >
                              {formatLabel(t.status)}
                            </Typography>
                          </Stack>
                        </Box>

                        {idx < pipelineTasks.length - 1 && (
                          <Box
                            aria-hidden="true"
                            sx={{
                              display: { xs: 'none', sm: 'flex' },
                              alignItems: 'center',
                              pb: 4,
                              color: 'divider',
                            }}
                          >
                            <Box
                              component={motion.div}
                              animate={
                                replayStep === idx && !shouldReduceMotion
                                  ? { x: [0, 4, 0], opacity: [0.5, 1, 0.5] }
                                  : { x: 0, opacity: 1 }
                              }
                              transition={{ duration: 0.5 }}
                              sx={(theme) => ({
                                display: 'flex',
                                alignItems: 'center',
                                color:
                                  isCompleted || replayStep === idx
                                    ? theme.palette.primary.main
                                    : theme.palette.divider,
                              })}
                            >
                              <svg width="36" height="12" viewBox="0 0 36 12" fill="none">
                                <line
                                  x1="0"
                                  y1="6"
                                  x2="30"
                                  y2="6"
                                  stroke="currentColor"
                                  strokeWidth="1.5"
                                />
                                <path
                                  d="M27 2.5 L32 6 L27 9.5"
                                  stroke="currentColor"
                                  strokeWidth="1.5"
                                  strokeLinecap="round"
                                  strokeLinejoin="round"
                                />
                              </svg>
                            </Box>
                          </Box>
                        )}
                      </Box>
                    );
                  })}
                </Box>

                {/* Active Stage Log & Quick Actions Strip */}
                {activeStageTask && (
                  <Paper
                    variant="outlined"
                    sx={(theme) => ({
                      borderRadius: 2,
                      bgcolor: theme.palette.background.subtle,
                      overflow: 'hidden',
                    })}
                  >
                    <Box
                      sx={{
                        px: 2.25,
                        py: 1.5,
                        display: 'flex',
                        flexDirection: { xs: 'column', sm: 'row' },
                        justifyContent: 'space-between',
                        alignItems: { xs: 'flex-start', sm: 'center' },
                        gap: 1.5,
                        bgcolor: 'background.paper',
                        borderBottom: 1,
                        borderColor: 'divider',
                      }}
                    >
                      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                        <Typography variant="subtitle2">
                          #{activeStageTask.id} · {activeStageTask.title}
                        </Typography>
                        <StatusChip value={activeStageTask.status} />
                      </Stack>
                      <Stack direction="row" spacing={1}>
                        <Button
                          size="small"
                          variant="outlined"
                          onClick={() => handleWorkflow(activeStageTask.id, 'start')}
                          disabled={
                            activeStageTask.status === 'IN_PROGRESS' ||
                            activeStageTask.status === 'COMPLETED'
                          }
                        >
                          Start
                        </Button>
                        <Button
                          size="small"
                          variant="contained"
                          color="success"
                          onClick={() => handleWorkflow(activeStageTask.id, 'complete')}
                          disabled={activeStageTask.status === 'COMPLETED'}
                        >
                          Complete
                        </Button>
                        <Button
                          size="small"
                          variant="outlined"
                          color="error"
                          onClick={() => handleWorkflow(activeStageTask.id, 'block')}
                          disabled={
                            activeStageTask.status === 'BLOCKED' ||
                            activeStageTask.status === 'COMPLETED'
                          }
                        >
                          Block
                        </Button>
                      </Stack>
                    </Box>
                    <Box
                      sx={{
                        px: 2.25,
                        py: 1.75,
                        fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace',
                        fontSize: '0.8rem',
                        color: 'text.secondary',
                        display: 'flex',
                        flexDirection: 'column',
                        gap: 0.5,
                      }}
                    >
                      <Box>
                        Department:{' '}
                        <Box component="span" sx={{ color: 'text.primary' }}>
                          {activeStageTask.department?.departmentName ||
                            activeStageTask.departmentName ||
                            'Unassigned'}
                        </Box>{' '}
                        · Assignee:{' '}
                        <Box component="span" sx={{ color: 'text.primary' }}>
                          {activeStageTask.staff?.user?.name ||
                            activeStageTask.assignedStaffName ||
                            'Unassigned'}
                        </Box>
                      </Box>
                      {activeStageTask.description && (
                        <Box>{activeStageTask.description}</Box>
                      )}
                      {activeStageTask.dependsOnTaskId && (
                        <Box>Depends on Task #{activeStageTask.dependsOnTaskId}</Box>
                      )}
                    </Box>
                  </Paper>
                )}
              </Box>
            )}
          </Paper>

          {/* Complete Workflow Task Table */}
          <Paper>
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>ID</TableCell>
                    <TableCell>Title</TableCell>
                    <TableCell>Request</TableCell>
                    <TableCell>Department</TableCell>
                    <TableCell>Staff</TableCell>
                    <TableCell>Dependency</TableCell>
                    <TableCell>Status</TableCell>
                    <TableCell>Created</TableCell>
                    <TableCell align="right">Workflow Actions</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {filteredTasks.map((t) => (
                    <TableRow key={t.id} hover>
                      <TableCell
                        sx={{
                          fontWeight: 600,
                          whiteSpace: 'nowrap',
                          fontVariantNumeric: 'tabular-nums',
                        }}
                      >
                        #{t.id}
                      </TableCell>
                      <TableCell sx={{ fontWeight: 500, maxWidth: 240 }}>
                        <Typography variant="body2" fontWeight={500} noWrap>
                          {t.title}
                        </Typography>
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums' }}>
                        {t.supportRequest?.ticketCode ||
                          t.requestTicketCode ||
                          (t.supportRequest?.id ? `#${t.supportRequest.id}` : '—')}
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        {t.department?.departmentName || t.departmentName || '—'}
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        {t.staff?.user?.name || t.assignedStaffName || 'Unassigned'}
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap' }}>
                        {t.dependsOnTaskId ? `Task #${t.dependsOnTaskId}` : 'None'}
                      </TableCell>
                      <TableCell>
                        <StatusChip value={t.status} />
                      </TableCell>
                      <TableCell sx={{ whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums' }}>
                        {formatDateTime(t.createdAt)}
                      </TableCell>
                      <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                        <Stack direction="row" spacing={1} sx={{ justifyContent: 'flex-end' }}>
                          <Button
                            size="small"
                            variant="outlined"
                            onClick={() => handleWorkflow(t.id, 'start')}
                            disabled={t.status === 'IN_PROGRESS' || t.status === 'COMPLETED'}
                          >
                            Start
                          </Button>
                          <Button
                            size="small"
                            variant="contained"
                            color="success"
                            onClick={() => handleWorkflow(t.id, 'complete')}
                            disabled={t.status === 'COMPLETED'}
                          >
                            Complete
                          </Button>
                          <Button
                            size="small"
                            variant="outlined"
                            color="error"
                            onClick={() => handleWorkflow(t.id, 'block')}
                            disabled={t.status === 'BLOCKED' || t.status === 'COMPLETED'}
                          >
                            Block
                          </Button>
                        </Stack>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          </Paper>
        </Stack>
      )}

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>Create Workflow Task</DialogTitle>
        <Box component="form" onSubmit={handleCreateTask}>
          <DialogContent>
            <Stack spacing={2}>
              <FormControl size="small" fullWidth required>
                <InputLabel>Support Request</InputLabel>
                <Select
                  label="Support Request"
                  value={form.requestId}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, requestId: e.target.value }))
                  }
                >
                  {requests.map((r) => (
                    <MenuItem key={r.id} value={String(r.id)}>
                      {r.ticketCode || `#${r.id}`} — {r.title}
                    </MenuItem>
                  ))}
                </Select>
              </FormControl>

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

              <FormControl size="small" fullWidth>
                <InputLabel>Staff (Optional)</InputLabel>
                <Select
                  label="Staff (Optional)"
                  value={form.staffId}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, staffId: e.target.value }))
                  }
                >
                  <MenuItem value="">Unassigned</MenuItem>
                  {staffList.map((s) => (
                    <MenuItem key={s.id} value={String(s.id)}>
                      {s.user?.name} ({s.department?.departmentName || 'No Dept'})
                    </MenuItem>
                  ))}
                </Select>
              </FormControl>

              <TextField
                label="Task Title"
                size="small"
                fullWidth
                required
                value={form.title}
                onChange={(e) =>
                  setForm((p) => ({ ...p, title: e.target.value }))
                }
              />

              <TextField
                label="Description"
                size="small"
                fullWidth
                multiline
                rows={3}
                value={form.description}
                onChange={(e) =>
                  setForm((p) => ({ ...p, description: e.target.value }))
                }
              />

              <FormControl size="small" fullWidth>
                <InputLabel>Depends On Task (Optional)</InputLabel>
                <Select
                  label="Depends On Task (Optional)"
                  value={form.dependsOnTaskId}
                  onChange={(e) =>
                    setForm((p) => ({ ...p, dependsOnTaskId: e.target.value }))
                  }
                >
                  <MenuItem value="">None</MenuItem>
                  {tasks.map((t) => (
                    <MenuItem key={t.id} value={String(t.id)}>
                      #{t.id} — {t.title}
                    </MenuItem>
                  ))}
                </Select>
              </FormControl>
            </Stack>
          </DialogContent>
          <DialogActions sx={{ px: 3, pb: 2.5, gap: 1 }}>
            <Button onClick={() => setDialogOpen(false)} variant="outlined" color="inherit">
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={saving}>
              {saving ? 'Creating...' : 'Create Task'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>
    </Box>
  );
}
