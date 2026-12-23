import { Chip } from '@mui/material';
import { formatLabel } from '../constants';

const PILL_STYLES = {
  // Mint green pastel (#feature style)
  mint: { bg: '#C2E8C7', color: '#14532D' },
  // Soft coral rose pastel (#bug style)
  coral: { bg: '#FACDCD', color: '#7F1D1D' },
  // Warm peach-orange pastel
  peach: { bg: '#FCDCC8', color: '#7C2D12' },
  // Warm butter amber pastel
  amber: { bg: '#FDE7B2', color: '#694106' },
  // Fresh aqua-sage pastel
  aqua: { bg: '#CBEBE2', color: '#0F4C3E' },
  // Soft lavender-stone neutral pastel
  neutral: { bg: '#ECEFEF', color: '#374151' },
};

const TONE_MAP = {
  // Request statuses (frontend & backend)
  OPEN: 'aqua',
  SUBMITTED: 'neutral',
  ANALYZING: 'aqua',
  ASSIGNED: 'aqua',
  IN_PROGRESS: 'amber',
  WAITING: 'amber',
  PENDING: 'amber',
  RESOLVED: 'mint',
  CLOSED: 'neutral',
  ESCALATED: 'coral',

  // Task statuses
  ACCEPTED: 'aqua',
  BLOCKED: 'coral',
  COMPLETED: 'mint',
  OVERDUE: 'coral',

  // Priority / Urgency / Risk
  LOW: 'mint',
  NORMAL: 'mint',
  MEDIUM: 'amber',
  HIGH: 'coral',
  URGENT: 'peach',
  CRITICAL: 'coral',

  // Roles
  ADMIN: 'aqua',
  STAFF: 'mint',
  STUDENT: 'neutral',

  // Notifications
  REQUEST_CREATED: 'aqua',
  REQUEST_ASSIGNED: 'aqua',
  REQUEST_RESOLVED: 'mint',
  REQUEST_ESCALATED: 'coral',
  STATUS_UPDATED: 'aqua',
};

export default function StatusChip({ value, label, size = 'small' }) {
  if (!value && !label) return null;
  const key = String(value || '').toUpperCase();
  const toneKey = TONE_MAP[key] || 'neutral';
  const pill = PILL_STYLES[toneKey] || PILL_STYLES.neutral;
  const displayLabel = label || formatLabel(key);

  return (
    <Chip
      label={displayLabel}
      size={size}
      sx={{
        bgcolor: pill.bg,
        color: pill.color,
        border: 'none',
        borderRadius: 999,
        fontWeight: 600,
        fontSize: size === 'small' ? '0.78rem' : '0.84rem',
        letterSpacing: '-0.005em',
        height: size === 'small' ? 25 : 29,
        '& .MuiChip-label': {
          px: size === 'small' ? 1.35 : 1.6,
        },
        transition: 'background-color 180ms ease, color 180ms ease, filter 180ms ease',
        '@media (prefers-reduced-motion: reduce)': {
          transition: 'none',
        },
      }}
    />
  );
}
