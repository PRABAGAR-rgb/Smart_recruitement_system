export function formatEnumLabel(value) {
  if (!value) return '—';
  return value
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}

export function formatDate(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const pad = (n) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}-${pad(date.getMonth() + 1)}-${date.getFullYear()}`;
}

export function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return `${formatDate(date)} ${date.toLocaleTimeString('en-IN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
    timeZone: 'Asia/Kolkata',
  })} IST`;
}

export function formatFileSize(bytes) {
  if (!bytes && bytes !== 0) return '—';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function formatSalaryRange(minSalary, maxSalary, currency = '', salaryPeriod = '') {
  if (minSalary == null && maxSalary == null) return null;
  const fmt = (n) => Number(n).toLocaleString();
  const prefix = currency ? `${currency} ` : '';
  const suffix = salaryPeriod ? ` / ${formatEnumLabel(salaryPeriod)}` : '';
  if (minSalary != null && maxSalary != null) return `${prefix}${fmt(minSalary)} – ${fmt(maxSalary)}${suffix}`;
  if (minSalary != null) return `From ${prefix}${fmt(minSalary)}${suffix}`;
  return `Up to ${prefix}${fmt(maxSalary)}${suffix}`;
}

export function formatJobStatusLabel(status) {
  switch (status) {
    case 'OPEN':
      return 'Published';
    case 'PENDING_APPROVAL':
      return 'Pending Approval';
    case 'CHANGES_REQUESTED':
      return 'Changes Requested';
    case 'DRAFT':
      return 'Draft';
    case 'PAUSED':
      return 'Paused';
    case 'FILLED':
      return 'Filled';
    case 'CLOSED':
      return 'Closed';
    case 'ARCHIVED':
      return 'Archived';
    default:
      return formatEnumLabel(status);
  }
}

export function getJobStatusBadge(status) {
  switch (status) {
    case 'OPEN':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'PENDING_APPROVAL':
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    case 'CHANGES_REQUESTED':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    case 'DRAFT':
      return 'bg-amber-50 text-amber-700 border-amber-200';
    case 'PAUSED':
      return 'bg-orange-50 text-orange-700 border-orange-200';
    case 'FILLED':
      return 'bg-teal-50 text-teal-700 border-teal-200';
    case 'CLOSED':
      return 'bg-slate-100 text-slate-700 border-slate-200';
    case 'ARCHIVED':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

export function getStageBadge(stage) {
  switch (stage) {
    case 'APPLIED':
    case 'SUBMITTED':
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    case 'SCREENING':
    case 'UNDER_REVIEW':
      return 'bg-sky-50 text-sky-700 border-sky-200';
    case 'SHORTLISTED':
      return 'bg-teal-50 text-teal-700 border-teal-200';
    case 'INTERVIEW':
      return 'bg-violet-50 text-violet-700 border-violet-200';
    case 'OFFER':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'HIRED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'REJECTED':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    case 'WITHDRAWN':
      return 'bg-slate-100 text-slate-600 border-slate-300';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

export function formatCandidateStageLabel(stage) {
  switch ((stage || '').toUpperCase()) {
    case 'APPLIED':
    case 'SUBMITTED':
      return 'Submitted';
    case 'SCREENING':
    case 'UNDER_REVIEW':
      return 'Under Review';
    case 'SHORTLISTED':
      return 'Shortlisted';
    case 'INTERVIEW':
      return 'Interview';
    case 'OFFER':
      return 'Offer';
    case 'HIRED':
      return 'Hired';
    case 'REJECTED':
      return 'Rejected';
    case 'WITHDRAWN':
      return 'Withdrawn';
    default:
      return formatEnumLabel(stage);
  }
}

export function getInterviewStatusBadge(status) {
  switch (status) {
    case 'SCHEDULED':
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    case 'IN_PROGRESS':
      return 'bg-sky-50 text-sky-700 border-sky-200';
    case 'RESCHEDULED':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'COMPLETED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'CANCELLED':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

export function getRecommendationBadge(recommendation) {
  switch (recommendation) {
    case 'STRONG_HIRE':
    case 'SELECT':
      return 'bg-emerald-100 text-emerald-800 border-emerald-300';
    case 'HIRE':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'HOLD':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'REJECT':
    case 'NO_HIRE':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

export function normalizeTimeZone(tz) {
  if (!tz || tz === 'Asia/Calcutta') return 'Asia/Kolkata';
  return tz;
}

export function formatTimeZoneOption(tz) {
  const normalized = normalizeTimeZone(tz);
  if (normalized === 'Asia/Kolkata') {
    return 'Asia/Kolkata — IST (UTC+05:30)';
  }
  return normalized;
}

export function getDefaultTimeZones() {
  const rawBrowserTz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'Asia/Kolkata';
  const browserTz = normalizeTimeZone(rawBrowserTz);
  const base = [
    'Asia/Kolkata',
    browserTz,
    'UTC',
    'America/New_York',
    'America/Chicago',
    'America/Los_Angeles',
    'Europe/London',
    'Europe/Berlin',
    'Asia/Singapore',
    'Australia/Sydney',
  ];
  return Array.from(new Set(base));
}

export function getOfferStatusBadge(status) {
  switch (status) {
    case 'DRAFT':
      return 'bg-slate-100 text-slate-700 border-slate-200';
    case 'SENT':
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    case 'ACCEPTED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'DECLINED':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    case 'EXPIRED':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'WITHDRAWN':
      return 'bg-slate-200 text-slate-700 border-slate-300';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

export function getDecisionBadge(decisionType) {
  switch (decisionType) {
    case 'HIRE':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'REJECT':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    case 'KEEP_IN_STAGE':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

export function getOnboardingStatusBadge(status) {
  switch (status) {
    case 'COMPLETED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'IN_PROGRESS':
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    case 'SKIPPED':
      return 'bg-slate-100 text-slate-600 border-slate-200';
    case 'PENDING':
    default:
      return 'bg-amber-50 text-amber-800 border-amber-200';
  }
}

export function formatCompensation(amount, currency = 'USD', frequency = 'ANNUAL') {
  if (amount == null) return '—';
  const formattedNumber = Number(amount).toLocaleString(undefined, {
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,
  });
  return `${currency} ${formattedNumber} / ${formatEnumLabel(frequency)}`;
}
