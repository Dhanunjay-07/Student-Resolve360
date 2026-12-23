export const ROLES = {
  STUDENT: 'STUDENT',
  STAFF: 'STAFF',
  ADMIN: 'ADMIN',
};

export const REQUEST_CATEGORIES = [
  'ACADEMIC',
  'EXAMINATION',
  'TECHNICAL',
  'HOSTEL',
  'FEES',
  'SCHOLARSHIP',
  'INFRASTRUCTURE',
  'GENERAL_ADMINISTRATION',
  'OTHER',
];

export const SEVERITY_LEVELS = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

export const REQUEST_STATUSES = [
  'SUBMITTED',
  'ANALYZING',
  'ASSIGNED',
  'IN_PROGRESS',
  'WAITING',
  'RESOLVED',
  'CLOSED',
  'ESCALATED',
];

export const TASK_STATUSES = [
  'PENDING',
  'ACCEPTED',
  'IN_PROGRESS',
  'BLOCKED',
  'COMPLETED',
  'OVERDUE',
];

export function getDashboardPathForRole(role) {
  switch (role) {
    case ROLES.ADMIN:
      return '/admin/dashboard';
    case ROLES.STAFF:
      return '/staff/dashboard';
    case ROLES.STUDENT:
    default:
      return '/student/dashboard';
  }
}

export function formatDateTime(value) {
  if (!value) return '—';
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return String(value);
  return parsed.toLocaleString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function formatLabel(value) {
  if (!value) return '—';
  return String(value)
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}
