import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Divider,
  FormControl,
  FormControlLabel,
  Grid,
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Stack,
  Step,
  StepLabel,
  Stepper,
  Switch,
  TextField,
  Typography,
} from '@mui/material';
import {
  ArrowBack,
  AttachFile,
  AutoFixHigh,
  ChatBubbleOutlineOutlined,
  Download,
  History as HistoryIcon,
  LockOutlined,
  Security,
  Send,
  UploadFile,
} from '@mui/icons-material';
import { alpha } from '@mui/material/styles';
import { useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useToast } from '../../context/ToastContext';
import {
  aiService,
  departmentService,
  requestService,
  resolutionService,
  routingService,
  staffService,
} from '../../services';
import { extractErrorMessage } from '../../api/apiClient';
import {
  formatDateTime,
  formatLabel,
  REQUEST_STATUSES,
  ROLES,
} from '../../constants';
import { DetailSkeleton } from '../../components/LoadingSkeleton';
import PageHeader from '../../components/PageHeader';
import StatusChip from '../../components/StatusChip';

const STUDENT_STEPS = ['Submitted', 'Assigned', 'In Progress', 'Resolved'];

function computeSlaState(request) {
  const hasSla = Boolean(request?.slaTargetHours || request?.slaDueAt);
  if (!hasSla) {
    return { hasSla: false, isOverdue: false, isResolved: false };
  }
  const backendStatus = String(
    request?.backendStatus || request?.status || ''
  ).toUpperCase();
  const isResolved = backendStatus === 'RESOLVED' || backendStatus === 'CLOSED';
  const dueMs = request?.slaDueAt ? new Date(request.slaDueAt).getTime() : NaN;
  const isOverdue = Boolean(
    !isResolved && !Number.isNaN(dueMs) && dueMs < Date.now()
  );
  return { hasSla: true, isOverdue, isResolved };
}

function getStudentStepIndex(request) {
  const status = String(
    request?.backendStatus || request?.status || 'SUBMITTED'
  ).toUpperCase();
  if (status === 'RESOLVED' || status === 'CLOSED') return 3;
  if (status === 'IN_PROGRESS' || status === 'WAITING' || status === 'PENDING') {
    return 2;
  }
  if (status === 'ASSIGNED' || request?.departmentName || request?.assignedStaffName) {
    return 1;
  }
  return 0;
}

export default function RequestDetailsPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { role } = useAuth();
  const { showToast } = useToast();

  const isStaffOrAdmin = role === ROLES.STAFF || role === ROLES.ADMIN;
  const isAdmin = role === ROLES.ADMIN;

  const [request, setRequest] = useState(null);
  const [history, setHistory] = useState([]);
  const [comments, setComments] = useState([]);
  const [attachments, setAttachments] = useState([]);
  const [uploadingAttachment, setUploadingAttachment] = useState(false);
  const [downloadingId, setDownloadingId] = useState(null);
  const [commentText, setCommentText] = useState('');
  const [isInternalComment, setIsInternalComment] = useState(false);
  const [commentSubmitting, setCommentSubmitting] = useState(false);
  const [departments, setDepartments] = useState([]);
  const [staffList, setStaffList] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [actionLoading, setActionLoading] = useState(false);

  const [selectedDeptId, setSelectedDeptId] = useState('');
  const [selectedStaffId, setSelectedStaffId] = useState('');
  const [selectedStatus, setSelectedStatus] = useState('');
  const [remarks, setRemarks] = useState('');

  const [aiResult, setAiResult] = useState(null);
  const [riskResult, setRiskResult] = useState(null);

  const refreshHistory = useCallback(async () => {
    try {
      const items = await requestService.getHistory(id);
      if (Array.isArray(items)) {
        setHistory(
          isStaffOrAdmin
            ? items
            : items.filter(
                (h) =>
                  h.title !== 'Internal Note Added' && h.remarks !== 'Internal note'
              )
        );
      }
    } catch {
      // Keep existing history if refresh fails
    }
  }, [id, isStaffOrAdmin]);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const [reqData, histData] = await Promise.all([
        requestService.getById(id),
        requestService.getHistory(id).catch(() => null),
      ]);
      setRequest(reqData);
      setAttachments(
        Array.isArray(reqData?.attachments) ? reqData.attachments : []
      );
      const rawComments = Array.isArray(reqData?.comments) ? reqData.comments : [];
      setComments(
        isStaffOrAdmin ? rawComments : rawComments.filter((c) => !c.isInternal)
      );
      const rawHistory = Array.isArray(histData)
        ? histData
        : Array.isArray(reqData?.history)
          ? reqData.history
          : [];
      setHistory(
        isStaffOrAdmin
          ? rawHistory
          : rawHistory.filter(
              (h) =>
                h.title !== 'Internal Note Added' && h.remarks !== 'Internal note'
            )
      );
      const deptId = reqData.departmentId ?? reqData.department?.id;
      const staffId = reqData.staffId ?? reqData.staff?.id;
      setSelectedDeptId(deptId ? String(deptId) : '');
      setSelectedStaffId(staffId ? String(staffId) : '');
      setSelectedStatus(reqData.backendStatus || reqData.status || 'SUBMITTED');

      if (isAdmin) {
        const [depts, staff] = await Promise.all([
          departmentService.getAll(),
          staffService.getAll(),
        ]);
        setDepartments(depts);
        setStaffList(staff);
      }
    } catch (err) {
      const msg = extractErrorMessage(err, 'Failed to load request details.');
      setLoadError(msg);
      showToast(msg, 'error');
    } finally {
      setLoading(false);
    }
  }, [id, isAdmin, isStaffOrAdmin, showToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleRunTriage = async () => {
    if (!request) return;
    setActionLoading(true);
    try {
      const result = await aiService.triage({
        requestText: request.description || request.title,
        title: request.title,
      });
      setAiResult(result);
      showToast('AI triage completed.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'AI triage failed.'), 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleRunRisk = async () => {
    if (!request) return;
    setActionLoading(true);
    try {
      const result = await aiService.analyzeRisk({
        requestText: request.description || request.title,
        title: request.title,
        category: request.category,
        priority: request.priority,
      });
      setRiskResult(result);
      showToast('AI risk analysis completed.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'AI risk analysis failed.'), 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleAddComment = async (e) => {
    e.preventDefault();
    const trimmed = commentText.trim();
    if (!trimmed) {
      showToast('Please enter a comment before posting.', 'warning');
      return;
    }
    setCommentSubmitting(true);
    try {
      const created = await requestService.addComment(id, {
        text: trimmed,
        isInternal: isStaffOrAdmin ? isInternalComment : false,
      });
      setComments((prev) => [...prev, created]);
      setCommentText('');
      setIsInternalComment(false);
      await Promise.all([
        refreshHistory(),
        requestService
          .getById(id)
          .then((fresh) => {
            if (fresh) setRequest(fresh);
          })
          .catch(() => {}),
      ]);
      showToast(
        created.isInternal ? 'Internal note added.' : 'Comment posted.',
        'success'
      );
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to post comment.'), 'error');
    } finally {
      setCommentSubmitting(false);
    }
  };

  const handleUploadAttachment = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    setUploadingAttachment(true);
    try {
      const uploaded = await requestService.uploadAttachment(id, file);
      setAttachments((prev) => [...prev, uploaded]);
      showToast(`Uploaded "${uploaded.fileName || file.name}".`, 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to upload attachment.'), 'error');
    } finally {
      setUploadingAttachment(false);
    }
  };

  const handleDownloadAttachment = async (att) => {
    setDownloadingId(att.id);
    try {
      const blob = await requestService.downloadAttachment(id, att.id);
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = att.fileName || att.name || `attachment-${att.id}`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to download attachment.'), 'error');
    } finally {
      setDownloadingId(null);
    }
  };

  const handleAssignDepartment = async () => {
    if (!selectedDeptId) return;
    setActionLoading(true);
    try {
      const updated = await routingService.assignDepartment(id, Number(selectedDeptId));
      setRequest(updated);
      await refreshHistory();
      showToast('Department assigned.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to assign department.'), 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleAssignStaff = async () => {
    if (!selectedStaffId) return;
    setActionLoading(true);
    try {
      const updated = await routingService.assignStaff(id, Number(selectedStaffId));
      setRequest(updated);
      await refreshHistory();
      showToast('Staff assigned.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to assign staff.'), 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleAutoAssign = async () => {
    setActionLoading(true);
    try {
      const updated = await routingService.autoAssign(id);
      setRequest(updated);
      const nextStaffId = updated.staffId ?? updated.staff?.id;
      setSelectedStaffId(nextStaffId ? String(nextStaffId) : '');
      await refreshHistory();
      showToast('Staff auto-assigned.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Auto-assign failed.'), 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleStatusUpdate = async () => {
    if (!request || !selectedStatus) return;
    setActionLoading(true);
    try {
      const updated = await requestService.update(id, {
        ...request,
        status: selectedStatus,
      });
      setRequest(updated);
      await refreshHistory();
      showToast('Request status updated.', 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, 'Failed to update status.'), 'error');
    } finally {
      setActionLoading(false);
    }
  };

  const handleResolutionAction = async (action) => {
    setActionLoading(true);
    try {
      let updated;
      if (action === 'resolve') {
        updated = await resolutionService.resolve(id, remarks || 'Resolved by staff');
      } else if (action === 'reopen') {
        updated = await resolutionService.reopen(id);
      } else {
        updated = await resolutionService.close(id);
      }
      setRequest(updated);
      setSelectedStatus(updated.backendStatus || updated.status);
      await refreshHistory();
      showToast(`Request ${action}d.`, 'success');
    } catch (err) {
      showToast(extractErrorMessage(err, `Failed to ${action} request.`), 'error');
    } finally {
      setActionLoading(false);
    }
  };

  if (loading) {
    return <DetailSkeleton />;
  }

  if (loadError && !request) {
    return (
      <Alert
        severity="error"
        action={
          <Button color="inherit" size="small" onClick={loadData}>
            Retry
          </Button>
        }
      >
        {loadError}
      </Alert>
    );
  }

  if (!request) {
    return <Alert severity="warning">Support request not found.</Alert>;
  }

  const departmentStaff = selectedDeptId
    ? staffList.filter(
        (s) => String(s.department?.id) === String(selectedDeptId) && s.available
      )
    : staffList;

  const activeStep = getStudentStepIndex(request);
  const currentBackendStatus = String(
    request.backendStatus || request.status || ''
  ).toUpperCase();
  const slaState = computeSlaState(request);

  return (
    <Box>
      <PageHeader
        title={`${request.ticketCode || `Request #${request.id}`}: ${request.title || 'Untitled Request'}`}
        subtitle={`Submitted ${formatDateTime(request.createdAt)}`}
        action={
          <Button
            startIcon={<ArrowBack />}
            variant="outlined"
            onClick={() => navigate(-1)}
          >
            Back
          </Button>
        }
      />

      <Grid container spacing={3}>
        {/* Left column */}
        <Grid size={{ xs: 12, md: 7 }}>
          <Paper sx={{ p: 3, mb: 3 }}>
            <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap', mb: 2.5, gap: 0.75 }}>
              <StatusChip value={request.status} />
              {request.priority && <StatusChip value={request.priority} />}
              {request.urgency && <StatusChip value={request.urgency} />}
            </Stack>

            <Typography variant="subtitle2" color="text.secondary" gutterBottom>
              Description
            </Typography>
            <Typography
              variant="body1"
              sx={{ whiteSpace: 'pre-wrap', mb: 3, overflowWrap: 'anywhere' }}
            >
              {request.description || 'No description provided.'}
            </Typography>

            <Divider sx={{ my: 2 }} />

            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Typography variant="caption" color="text.secondary">
                  Category
                </Typography>
                <Typography variant="body2" fontWeight={600}>
                  {formatLabel(request.category)}
                </Typography>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Typography variant="caption" color="text.secondary">
                  Department
                </Typography>
                <Typography variant="body2" fontWeight={600}>
                  {request.departmentName || request.department?.departmentName || 'Unassigned'}
                </Typography>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Typography variant="caption" color="text.secondary">
                  Student
                </Typography>
                <Typography variant="body2" fontWeight={600}>
                  {request.studentName ||
                    request.student?.user?.name ||
                    request.studentNumber ||
                    request.student?.studentId ||
                    '—'}
                </Typography>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Typography variant="caption" color="text.secondary">
                  Assigned Staff
                </Typography>
                <Typography variant="body2" fontWeight={600}>
                  {request.assignedStaffName ||
                    request.staffName ||
                    request.staff?.user?.name ||
                    'Unassigned'}
                </Typography>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Typography variant="caption" color="text.secondary">
                  SLA Status &amp; Due
                </Typography>
                {slaState.hasSla ? (
                  <Stack spacing={0.5} sx={{ mt: 0.25 }}>
                    <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                      <Typography
                        variant="body2"
                        fontWeight={600}
                        sx={{ fontVariantNumeric: 'tabular-nums' }}
                      >
                        {request.slaTargetHours ? `${request.slaTargetHours}h` : 'SLA'}
                        {request.slaDueAt ? ` · Due ${formatDateTime(request.slaDueAt)}` : ''}
                      </Typography>
                      {slaState.isOverdue ? (
                        <StatusChip value="OVERDUE" label="Overdue" />
                      ) : slaState.isResolved ? (
                        <StatusChip value="RESOLVED" label="Completed" />
                      ) : (
                        <StatusChip value="ASSIGNED" label="On Track" />
                      )}
                    </Stack>
                    <Typography
                      variant="caption"
                      color="text.secondary"
                      sx={{ fontVariantNumeric: 'tabular-nums' }}
                    >
                      First response:{' '}
                      {request.firstRespondedAt
                        ? formatDateTime(request.firstRespondedAt)
                        : 'Awaiting first response'}
                    </Typography>
                  </Stack>
                ) : (
                  <Typography variant="body2" fontWeight={600} color="text.secondary">
                    No SLA
                  </Typography>
                )}
              </Grid>
              {isStaffOrAdmin && (
                <Grid size={{ xs: 12, sm: 6 }}>
                  <Typography variant="caption" color="text.secondary">
                    Risk &amp; Escalation
                  </Typography>
                  <Typography variant="body2" fontWeight={600}>
                    {formatLabel(request.riskLevel || 'LOW')}
                    {request.escalationRequired ? ' · Escalation Required' : ' · Standard SLA'}
                  </Typography>
                </Grid>
              )}
            </Grid>

            {(request.aiSummary ||
              request.aiSuggestedDepartment ||
              (isStaffOrAdmin && request.aiReason)) && (
              <Alert severity="info" sx={{ mt: 3 }}>
                {request.aiSummary && (
                  <>
                    <Typography variant="subtitle2">AI Summary</Typography>
                    <Typography variant="body2">{request.aiSummary}</Typography>
                  </>
                )}
                {request.aiSuggestedDepartment && (
                  <Typography variant="body2" sx={{ mt: request.aiSummary ? 1 : 0 }}>
                    <strong>AI Suggested Department:</strong> {request.aiSuggestedDepartment}
                  </Typography>
                )}
                {isStaffOrAdmin && request.aiReason && (
                  <Typography variant="caption" display="block" sx={{ mt: 0.5 }}>
                    {request.aiReason}
                  </Typography>
                )}
              </Alert>
            )}
          </Paper>

          {isStaffOrAdmin && (
            <Paper sx={{ p: 3, mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                AI Triage &amp; Risk Analysis
              </Typography>
              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5} mb={2}>
                <Button
                  variant="outlined"
                  color="secondary"
                  startIcon={<AutoFixHigh />}
                  onClick={handleRunTriage}
                  disabled={actionLoading}
                >
                  Run AI Triage
                </Button>
                <Button
                  variant="outlined"
                  color="warning"
                  startIcon={<Security />}
                  onClick={handleRunRisk}
                  disabled={actionLoading}
                >
                  Run Risk Analysis
                </Button>
              </Stack>

              {aiResult && (
                <Alert severity="info" sx={{ mb: 2 }}>
                  <Typography variant="subtitle2">
                    Suggested Department: {aiResult.suggested_department} ({formatLabel(aiResult.category)})
                  </Typography>
                  <Typography variant="body2">
                    Priority: {formatLabel(aiResult.priority)} · Urgency: {formatLabel(aiResult.urgency)}
                  </Typography>
                  <Typography variant="body2" sx={{ mt: 0.5 }}>
                    {aiResult.summary} — {aiResult.reason}
                  </Typography>
                </Alert>
              )}

              {riskResult && (
                <Alert
                  severity={riskResult.escalation_required ? 'warning' : 'success'}
                >
                  <Typography variant="subtitle2">
                    Risk Level: {formatLabel(riskResult.risk_level)} · Escalation Required:{' '}
                    {riskResult.escalation_required ? 'Yes' : 'No'}
                  </Typography>
                  <Typography variant="body2" sx={{ mt: 0.5 }}>
                    {riskResult.escalation_recommendation}
                  </Typography>
                  <Typography variant="caption" display="block" sx={{ mt: 0.5 }}>
                    Reason: {riskResult.escalation_reason}
                  </Typography>
                </Alert>
              )}
            </Paper>
          )}

          {/* Attachments */}
          <Paper sx={{ p: 3, mb: 3 }}>
            <Stack
              direction={{ xs: 'column', sm: 'row' }}
              sx={{
                justifyContent: 'space-between',
                alignItems: { xs: 'flex-start', sm: 'center' },
                gap: 1.5,
                mb: 2,
              }}
            >
              <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                <AttachFile fontSize="small" color="primary" />
                <Typography variant="h6">Attachments</Typography>
              </Stack>
              <Button
                component="label"
                variant="outlined"
                size="small"
                startIcon={<UploadFile fontSize="small" />}
                disabled={uploadingAttachment}
              >
                {uploadingAttachment ? 'Uploading...' : 'Upload File'}
                <input
                  type="file"
                  hidden
                  accept=".pdf,.png,.jpg,.jpeg,.webp,.gif,.txt,.csv,.doc,.docx,.xlsx"
                  onChange={handleUploadAttachment}
                />
              </Button>
            </Stack>

            {attachments.length === 0 ? (
              <Typography variant="body2" color="text.secondary">
                No files attached yet. Supported: PDF, images, TXT, CSV, Word, Excel (max 10 MB).
              </Typography>
            ) : (
              <Stack spacing={1}>
                {attachments.map((att) => (
                  <Box
                    key={att.id}
                    sx={(theme) => ({
                      px: 2,
                      py: 1.25,
                      borderRadius: 1.5,
                      border: `1px solid ${theme.palette.divider}`,
                      bgcolor: theme.palette.background.subtle,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: 1.5,
                    })}
                  >
                    <Box sx={{ minWidth: 0 }}>
                      <Typography variant="body2" fontWeight={600} noWrap>
                        {att.fileName || att.name}
                      </Typography>
                      <Typography
                        variant="caption"
                        color="text.secondary"
                        sx={{ fontVariantNumeric: 'tabular-nums' }}
                      >
                        {att.size || (att.sizeBytes ? `${att.sizeBytes} B` : 'File')}
                        {att.createdAt ? ` · ${formatDateTime(att.createdAt)}` : ''}
                      </Typography>
                    </Box>
                    <Button
                      size="small"
                      variant="outlined"
                      startIcon={<Download fontSize="small" />}
                      disabled={downloadingId === att.id}
                      onClick={() => handleDownloadAttachment(att)}
                      sx={{ flexShrink: 0 }}
                    >
                      {downloadingId === att.id ? 'Downloading...' : 'Download'}
                    </Button>
                  </Box>
                ))}
              </Stack>
            )}
          </Paper>

          {/* Comment Thread */}
          <Paper sx={{ p: 3, mb: 3 }}>
            <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 2 }}>
              <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                <ChatBubbleOutlineOutlined fontSize="small" color="primary" />
                <Typography variant="h6">Comments &amp; Updates</Typography>
              </Stack>
              <Typography variant="caption" color="text.secondary" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                {comments.length} {comments.length === 1 ? 'message' : 'messages'}
              </Typography>
            </Stack>

            {comments.length === 0 ? (
              <Typography variant="body2" color="text.secondary" sx={{ mb: 2.5 }}>
                No comments yet. Post a message below to share an update.
              </Typography>
            ) : (
              <Stack spacing={1.5} sx={{ mb: 2.5 }}>
                {comments.map((c) => {
                  const internal = Boolean(c.isInternal);
                  return (
                    <Box
                      key={c.id}
                      sx={(theme) => ({
                        p: 2,
                        borderRadius: 1.5,
                        border: `1px solid ${
                          internal
                            ? alpha(theme.palette.warning.main, 0.45)
                            : theme.palette.divider
                        }`,
                        bgcolor: internal
                          ? alpha(theme.palette.warning.main, 0.1)
                          : theme.palette.background.subtle,
                      })}
                    >
                      <Stack
                        direction="row"
                        sx={{
                          justifyContent: 'space-between',
                          alignItems: 'center',
                          flexWrap: 'wrap',
                          gap: 1,
                          mb: 0.75,
                        }}
                      >
                        <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                          <Typography variant="subtitle2">
                            {c.authorName || 'User'}
                          </Typography>
                          {c.authorRole && <StatusChip value={c.authorRole} />}
                          {internal && isStaffOrAdmin && (
                            <Chip
                              icon={<LockOutlined sx={{ fontSize: 14 }} />}
                              label="Internal Note"
                              size="small"
                              sx={(theme) => ({
                                height: 24,
                                bgcolor: alpha(theme.palette.warning.main, 0.22),
                                color: theme.palette.warning.dark,
                                border: `1px solid ${alpha(theme.palette.warning.main, 0.45)}`,
                                '& .MuiChip-icon': { color: theme.palette.warning.dark },
                              })}
                            />
                          )}
                        </Stack>
                        <Typography
                          variant="caption"
                          color="text.secondary"
                          sx={{ fontVariantNumeric: 'tabular-nums' }}
                        >
                          {formatDateTime(c.createdAt)}
                        </Typography>
                      </Stack>
                      <Typography
                        variant="body2"
                        sx={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}
                      >
                        {c.text}
                      </Typography>
                    </Box>
                  );
                })}
              </Stack>
            )}

            <Box component="form" onSubmit={handleAddComment}>
              <Stack spacing={1.5}>
                <TextField
                  label={
                    isStaffOrAdmin && isInternalComment
                      ? 'Internal Note (visible to Staff & Admin only)'
                      : 'Add a public comment'
                  }
                  size="small"
                  fullWidth
                  multiline
                  rows={2}
                  value={commentText}
                  onChange={(e) => setCommentText(e.target.value)}
                  placeholder="Write an update or question..."
                />
                <Stack
                  direction={{ xs: 'column', sm: 'row' }}
                  sx={{
                    justifyContent: 'space-between',
                    alignItems: { xs: 'flex-start', sm: 'center' },
                    gap: 1,
                  }}
                >
                  {isStaffOrAdmin ? (
                    <FormControlLabel
                      control={
                        <Switch
                          size="small"
                          checked={isInternalComment}
                          onChange={(e) => setIsInternalComment(e.target.checked)}
                          color="warning"
                        />
                      }
                      label={
                        <Typography variant="body2" color="text.secondary">
                          Internal note (hidden from student)
                        </Typography>
                      }
                    />
                  ) : (
                    <Typography variant="caption" color="text.secondary">
                      Comments are visible to assigned staff and administrators.
                    </Typography>
                  )}
                  <Button
                    type="submit"
                    variant="contained"
                    size="small"
                    color={isStaffOrAdmin && isInternalComment ? 'warning' : 'primary'}
                    startIcon={<Send fontSize="small" />}
                    disabled={commentSubmitting || !commentText.trim()}
                  >
                    {commentSubmitting
                      ? 'Posting...'
                      : isStaffOrAdmin && isInternalComment
                        ? 'Post Internal Note'
                        : 'Post Comment'}
                  </Button>
                </Stack>
              </Stack>
            </Box>
          </Paper>

          {/* Request History Timeline */}
          <Paper sx={{ p: 3 }}>
            <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 2 }}>
              <HistoryIcon fontSize="small" color="primary" />
              <Typography variant="h6">Request History</Typography>
            </Stack>

            {history.length === 0 ? (
              <Typography variant="body2" color="text.secondary">
                No history events recorded yet.
              </Typography>
            ) : (
              <Stack spacing={2}>
                {history.map((item, idx) => {
                  const isLast = idx === history.length - 1;
                  return (
                    <Box
                      key={item.id || `${item.title}-${idx}`}
                      sx={{ display: 'flex', gap: 1.75, position: 'relative' }}
                    >
                      <Box
                        sx={{
                          display: 'flex',
                          flexDirection: 'column',
                          alignItems: 'center',
                          pt: 0.5,
                        }}
                      >
                        <Box
                          sx={(theme) => ({
                            width: 10,
                            height: 10,
                            borderRadius: '50%',
                            bgcolor: theme.palette.primary.main,
                            boxShadow: `0 0 0 3px ${alpha(theme.palette.primary.main, 0.14)}`,
                            flexShrink: 0,
                          })}
                        />
                        {!isLast && (
                          <Box
                            sx={{
                              width: 2,
                              flexGrow: 1,
                              mt: 0.5,
                              bgcolor: 'divider',
                            }}
                          />
                        )}
                      </Box>

                      <Box sx={{ pb: isLast ? 0 : 1, minWidth: 0, flexGrow: 1 }}>
                        <Stack
                          direction="row"
                          sx={{
                            justifyContent: 'space-between',
                            alignItems: 'flex-start',
                            gap: 1,
                            flexWrap: 'wrap',
                          }}
                        >
                          <Typography variant="subtitle2">{item.title}</Typography>
                          <Typography
                            variant="caption"
                            color="text.secondary"
                            sx={{ fontVariantNumeric: 'tabular-nums', flexShrink: 0 }}
                          >
                            {formatDateTime(item.timestamp || item.updatedAt)}
                          </Typography>
                        </Stack>

                        {item.description && (
                          <Typography
                            variant="body2"
                            color="text.secondary"
                            sx={{ mt: 0.25, overflowWrap: 'anywhere' }}
                          >
                            {item.description}
                          </Typography>
                        )}

                        <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap', mt: 0.75, gap: 0.5 }}>
                          {item.actorName && (
                            <Typography variant="caption" color="text.secondary">
                              By <strong>{item.actorName}</strong>
                            </Typography>
                          )}
                          {item.previousStatus && item.newStatus && item.previousStatus !== item.newStatus && (
                            <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center' }}>
                              <StatusChip value={item.previousStatus} />
                              <Typography variant="caption" color="text.secondary">
                                →
                              </Typography>
                              <StatusChip value={item.newStatus} />
                            </Stack>
                          )}
                        </Stack>
                      </Box>
                    </Box>
                  );
                })}
              </Stack>
            )}
          </Paper>
        </Grid>

        {/* Right column: Staff/Admin actions OR Student progress & resolution */}
        {isStaffOrAdmin ? (
          <Grid size={{ xs: 12, md: 5 }}>
            <Paper sx={{ p: 3, mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                Workflow &amp; Status
              </Typography>

              <Stack spacing={2}>
                <FormControl size="small" fullWidth>
                  <InputLabel>Status</InputLabel>
                  <Select
                    label="Status"
                    value={selectedStatus}
                    onChange={(e) => setSelectedStatus(e.target.value)}
                  >
                    {REQUEST_STATUSES.map((s) => (
                      <MenuItem key={s} value={s}>
                        {formatLabel(s)}
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>
                <Button
                  variant="contained"
                  onClick={handleStatusUpdate}
                  disabled={actionLoading}
                >
                  Save Status
                </Button>

                <Divider />

                <TextField
                  label="Resolution Remarks"
                  size="small"
                  fullWidth
                  multiline
                  rows={2}
                  value={remarks}
                  onChange={(e) => setRemarks(e.target.value)}
                />
                <Stack direction="row" spacing={1}>
                  <Button
                    variant="contained"
                    color="success"
                    onClick={() => handleResolutionAction('resolve')}
                    disabled={actionLoading}
                    fullWidth
                  >
                    Resolve
                  </Button>
                  <Button
                    variant="outlined"
                    onClick={() => handleResolutionAction('reopen')}
                    disabled={actionLoading || currentBackendStatus !== 'RESOLVED'}
                    fullWidth
                  >
                    Reopen
                  </Button>
                  <Button
                    variant="outlined"
                    color="inherit"
                    onClick={() => handleResolutionAction('close')}
                    disabled={actionLoading || currentBackendStatus !== 'RESOLVED'}
                    fullWidth
                  >
                    Close
                  </Button>
                </Stack>
              </Stack>
            </Paper>

            <Paper sx={{ p: 3 }}>
              <Typography variant="h6" gutterBottom>
                Routing &amp; Assignment
              </Typography>
              <Stack spacing={2}>
                {isAdmin && (
                  <>
                    <FormControl size="small" fullWidth>
                      <InputLabel>Department</InputLabel>
                      <Select
                        label="Department"
                        value={selectedDeptId}
                        onChange={(e) => setSelectedDeptId(e.target.value)}
                      >
                        {departments.map((d) => (
                          <MenuItem key={d.id} value={String(d.id)}>
                            {d.departmentName}
                          </MenuItem>
                        ))}
                      </Select>
                    </FormControl>
                    <Button
                      variant="outlined"
                      onClick={handleAssignDepartment}
                      disabled={actionLoading || !selectedDeptId}
                    >
                      Assign Department
                    </Button>

                    <FormControl size="small" fullWidth>
                      <InputLabel>Staff Member</InputLabel>
                      <Select
                        label="Staff Member"
                        value={selectedStaffId}
                        onChange={(e) => setSelectedStaffId(e.target.value)}
                      >
                        {departmentStaff.map((s) => (
                          <MenuItem key={s.id} value={String(s.id)}>
                            {s.user?.name} ({s.designation || s.employeeId})
                          </MenuItem>
                        ))}
                      </Select>
                    </FormControl>
                    <Button
                      variant="outlined"
                      onClick={handleAssignStaff}
                      disabled={actionLoading || !selectedStaffId}
                    >
                      Assign Staff
                    </Button>
                  </>
                )}

                <Button
                  variant="contained"
                  color="secondary"
                  onClick={handleAutoAssign}
                  disabled={actionLoading || !(request.departmentId ?? request.department?.id)}
                >
                  Auto-Assign Available Staff
                </Button>
              </Stack>
            </Paper>
          </Grid>
        ) : (
          <Grid size={{ xs: 12, md: 5 }}>
            <Paper sx={{ p: 3, mb: 3 }}>
              <Typography variant="h6" gutterBottom>
                Request Progress
              </Typography>
              <Stepper activeStep={activeStep} orientation="vertical" sx={{ mt: 2 }}>
                {STUDENT_STEPS.map((label, idx) => (
                  <Step key={label} completed={idx < activeStep || (idx === 3 && activeStep === 3)}>
                    <StepLabel>{label}</StepLabel>
                  </Step>
                ))}
              </Stepper>
            </Paper>

            <Paper sx={{ p: 3 }}>
              <Typography variant="h6" gutterBottom>
                Service &amp; Resolution Summary
              </Typography>
              <Stack spacing={1.75} sx={{ mt: 1 }}>
                <Box>
                  <Typography variant="caption" color="text.secondary">
                    SLA Status
                  </Typography>
                  {slaState.hasSla ? (
                    <Stack spacing={0.5} sx={{ mt: 0.5 }}>
                      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                        {slaState.isOverdue ? (
                          <StatusChip value="OVERDUE" label="Overdue" />
                        ) : slaState.isResolved ? (
                          <StatusChip value="RESOLVED" label="Completed" />
                        ) : (
                          <StatusChip value="ASSIGNED" label="On Track" />
                        )}
                        <Typography
                          variant="body2"
                          fontWeight={600}
                          sx={{ fontVariantNumeric: 'tabular-nums' }}
                        >
                          {request.slaTargetHours ? `${request.slaTargetHours} hours` : ''}
                        </Typography>
                      </Stack>
                      {request.slaDueAt && (
                        <Typography
                          variant="body2"
                          color="text.secondary"
                          sx={{ fontVariantNumeric: 'tabular-nums' }}
                        >
                          Due: {formatDateTime(request.slaDueAt)}
                        </Typography>
                      )}
                      <Typography
                        variant="body2"
                        color="text.secondary"
                        sx={{ fontVariantNumeric: 'tabular-nums' }}
                      >
                        First Response:{' '}
                        {request.firstRespondedAt
                          ? formatDateTime(request.firstRespondedAt)
                          : 'Awaiting first response'}
                      </Typography>
                    </Stack>
                  ) : (
                    <Typography variant="body2" fontWeight={600} color="text.secondary">
                      No SLA
                    </Typography>
                  )}
                </Box>

                {request.resolutionNote && (
                  <Box>
                    <Typography variant="caption" color="text.secondary">
                      Resolution Remarks
                    </Typography>
                    <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
                      {request.resolutionNote}
                    </Typography>
                  </Box>
                )}

                {request.resolvedAt && (
                  <Box>
                    <Typography variant="caption" color="text.secondary">
                      Resolved At
                    </Typography>
                    <Typography
                      variant="body2"
                      fontWeight={600}
                      sx={{ fontVariantNumeric: 'tabular-nums' }}
                    >
                      {formatDateTime(request.resolvedAt)}
                    </Typography>
                  </Box>
                )}
              </Stack>
            </Paper>
          </Grid>
        )}
      </Grid>
    </Box>
  );
}
