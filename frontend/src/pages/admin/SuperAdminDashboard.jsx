import {
  AlertCircle,
  BarChart3,
  Briefcase,
  Building2,
  CheckCircle2,
  Eye,
  EyeOff,
  FileSearch,
  Flag,
  Loader2,
  Plus,
  Search,
  Settings,
  ShieldCheck,
  Users,
  XCircle,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { governanceApi } from '../../api/governanceApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime } from '../../utils/formatters';

const EMPTY_COMPANY_FORM = {
  name: '',
  industry: '',
  location: '',
  website: '',
  contactEmail: '',
  contactPhone: '',
  description: '',
};

const MODERATION_BADGES = {
  CLEAR: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  FLAGGED: 'bg-amber-50 text-amber-700 border-amber-200',
  HIDDEN_BY_ADMIN: 'bg-rose-50 text-rose-700 border-rose-200',
};

const APPROVAL_BADGES = {
  PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
  APPROVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  REJECTED: 'bg-rose-50 text-rose-700 border-rose-200',
};

export default function SuperAdminDashboard() {
  const { user } = useAuth();
  const [overview, setOverview] = useState(null);
  const [companies, setCompanies] = useState([]);
  const [moderatedJobs, setModeratedJobs] = useState([]);

  const [companyApprovalFilter, setCompanyApprovalFilter] = useState('');
  const [companyQuery, setCompanyQuery] = useState('');
  const [reportedOnly, setReportedOnly] = useState(false);
  const [jobModerationFilter, setJobModerationFilter] = useState('');
  const [jobQuery, setJobQuery] = useState('');

  const [showAddCompany, setShowAddCompany] = useState(false);
  const [companyForm, setCompanyForm] = useState(EMPTY_COMPANY_FORM);
  const [creatingCompany, setCreatingCompany] = useState(false);

  const [loading, setLoading] = useState(true);
  const [actionBusyKey, setActionBusyKey] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [overviewRes, companiesRes, jobsRes] = await Promise.all([
        governanceApi.getSuperAdminOverview(),
        governanceApi.listPlatformCompanies({
          approvalStatus: companyApprovalFilter || undefined,
          q: companyQuery.trim() || undefined,
        }),
        governanceApi.listModeratedJobs({
          moderationStatus: jobModerationFilter || undefined,
          reportedOnly: reportedOnly ? true : undefined,
          q: jobQuery.trim() || undefined,
        }),
      ]);
      setOverview(overviewRes?.data || null);
      setCompanies(companiesRes?.data || []);
      setModeratedJobs(jobsRes?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load platform overview.').message);
    } finally {
      setLoading(false);
    }
  }, [companyApprovalFilter, companyQuery, reportedOnly, jobModerationFilter, jobQuery]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCreateCompany = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setCreatingCompany(true);
    try {
      const res = await governanceApi.createApprovedCompany(companyForm);
      setNotice(`Created and approved company "${res?.data?.name || companyForm.name}".`);
      setCompanyForm(EMPTY_COMPANY_FORM);
      setShowAddCompany(false);
      await loadAll();
    } catch (err) {
      setError(extractApiError(err, 'Unable to create company.').message);
    } finally {
      setCreatingCompany(false);
    }
  };

  const handleReviewCompany = async (company, decision) => {
    const label = decision === 'APPROVED' ? 'approve' : 'reject';
    if (!window.confirm(`Are you sure you want to ${label} "${company.name}"?`)) {
      return;
    }
    const note = window.prompt(
      `Optional review note for ${company.name} (${decision}):`,
      company.moderationNote || ''
    );
    if (note === null) return;

    setError('');
    setNotice('');
    setActionBusyKey(`approval-${company.id}`);
    try {
      await governanceApi.reviewCompanyApproval(company.id, decision, note.trim());
      setNotice(`Company "${company.name}" marked as ${decision}.`);
      await loadAll();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update company approval status.').message);
    } finally {
      setActionBusyKey('');
    }
  };

  const handleToggleCompanyStatus = async (company) => {
    const nextActive = !company.active;
    const actionLabel = nextActive ? 'reactivate' : 'suspend';
    if (
      !window.confirm(
        `Are you sure you want to ${actionLabel} "${company.name}"?${
          nextActive ? '' : ' Its jobs will be hidden from public discovery.'
        }`
      )
    ) {
      return;
    }
    setError('');
    setNotice('');
    setActionBusyKey(`status-${company.id}`);
    try {
      await governanceApi.updateCompanyStatus(
        company.id,
        nextActive,
        nextActive ? 'Reactivated by Super Admin' : 'Suspended by Super Admin'
      );
      setNotice(`Company "${company.name}" ${nextActive ? 'reactivated' : 'suspended'}.`);
      await loadAll();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update company active state.').message);
    } finally {
      setActionBusyKey('');
    }
  };

  const handleModerateJob = async (job, nextStatus) => {
    const actionText =
      nextStatus === 'HIDDEN_BY_ADMIN'
        ? `hide "${job.title}" from public job listings`
        : nextStatus === 'CLEAR'
          ? `clear flags and restore "${job.title}"`
          : `flag "${job.title}" for review`;
    if (!window.confirm(`Confirm: ${actionText}?`)) {
      return;
    }

    setError('');
    setNotice('');
    setActionBusyKey(`job-${job.id}`);
    try {
      await governanceApi.moderateJob(job.id, nextStatus, `Moderation set to ${nextStatus}`);
      setNotice(`Job "${job.title}" updated to ${nextStatus}.`);
      await loadAll();
    } catch (err) {
      setError(extractApiError(err, 'Unable to moderate job opening.').message);
    } finally {
      setActionBusyKey('');
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        {/* Hero Header */}
        <div className="rounded-2xl bg-gradient-to-br from-slate-900 via-[#263B68] to-slate-900 p-8 text-white shadow-md">
          <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-xs font-semibold text-blue-100">
            <ShieldCheck className="h-3.5 w-3.5" />
            Super Admin — Platform Control
          </span>
          <h1 className="mt-3 text-2xl font-bold tracking-tight sm:text-3xl">
            Platform Governance &amp; Oversight Console
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-blue-100/90">
            Oversee platform-wide growth, approve or suspend company accounts, moderate reported
            vacancies, manage roles safely, and review audit history across every tenant.
          </p>
          <div className="mt-5 flex flex-wrap gap-3">
            <Link
              to="/admin/users"
              className="inline-flex items-center gap-2 rounded-xl bg-white/15 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/25"
            >
              <Users className="h-4 w-4" />
              User &amp; Role Management
            </Link>
            <Link
              to="/admin/settings"
              className="inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <Settings className="h-4 w-4" />
              Platform Settings
            </Link>
            <Link
              to="/admin/audit-logs"
              className="inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <FileSearch className="h-4 w-4" />
              Audit Logs
            </Link>
            <Link
              to="/manage/reports"
              className="inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <BarChart3 className="h-4 w-4" />
              Operational Reports
            </Link>
          </div>
        </div>

        {(error || notice) && (
          <div className="mt-6 space-y-2">
            {error && (
              <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            )}
            {notice && (
              <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{notice}</span>
              </div>
            )}
          </div>
        )}

        {/* Platform KPIs */}
        {overview && (
          <div className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between text-xs font-semibold uppercase tracking-wide text-slate-500">
                <span>Companies</span>
                <Building2 className="h-4 w-4 text-[#245B50]" />
              </div>
              <p className="mt-2 text-2xl font-bold text-slate-900">{overview.totalCompanies}</p>
              <p className="mt-1 text-xs text-slate-500">
                {overview.pendingCompanies} pending · {overview.suspendedCompanies} suspended
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between text-xs font-semibold uppercase tracking-wide text-slate-500">
                <span>Platform Users</span>
                <Users className="h-4 w-4 text-[#263B68]" />
              </div>
              <p className="mt-2 text-2xl font-bold text-slate-900">{overview.totalUsers}</p>
              <p className="mt-1 text-xs text-slate-500">
                {overview.companyAdminCount} company admins · {overview.recruiterCount} recruiters ·{' '}
                {overview.candidateCount} candidates
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between text-xs font-semibold uppercase tracking-wide text-slate-500">
                <span>Job Openings</span>
                <Briefcase className="h-4 w-4 text-[#704A27]" />
              </div>
              <p className="mt-2 text-2xl font-bold text-slate-900">{overview.totalJobs}</p>
              <p className="mt-1 text-xs text-slate-500">
                {overview.openJobs} open · {overview.reportedJobs} reported · {overview.hiddenJobs}{' '}
                hidden
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between text-xs font-semibold uppercase tracking-wide text-slate-500">
                <span>Applications</span>
                <BarChart3 className="h-4 w-4 text-[#51416F]" />
              </div>
              <p className="mt-2 text-2xl font-bold text-slate-900">{overview.totalApplications}</p>
              <p className="mt-1 text-xs text-slate-500">
                {overview.hiredApplications} candidates hired platform-wide
              </p>
            </div>
          </div>
        )}

        {/* Company Registrations & Lifecycle Governance */}
        <section className="mt-8 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
            <div>
              <h2 className="text-lg font-semibold text-slate-900">
                Company Registrations &amp; Tenant Governance
              </h2>
              <p className="text-xs text-slate-500">
                Approve pending registration proposals, reject invalid companies, or suspend/reactivate
                active employers.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setShowAddCompany((prev) => !prev)}
              className="inline-flex items-center gap-1.5 self-start rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-slate-800"
            >
              <Plus className="h-3.5 w-3.5" />
              {showAddCompany ? 'Close Form' : 'Create Approved Company'}
            </button>
          </div>

          {showAddCompany && (
            <form
              onSubmit={handleCreateCompany}
              className="mt-5 grid gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 sm:grid-cols-3"
            >
              <input
                type="text"
                required
                placeholder="Company Name *"
                value={companyForm.name}
                onChange={(e) => setCompanyForm((p) => ({ ...p, name: e.target.value }))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              />
              <input
                type="text"
                placeholder="Industry"
                value={companyForm.industry}
                onChange={(e) => setCompanyForm((p) => ({ ...p, industry: e.target.value }))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              />
              <input
                type="text"
                placeholder="Headquarters / Location"
                value={companyForm.location}
                onChange={(e) => setCompanyForm((p) => ({ ...p, location: e.target.value }))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              />
              <input
                type="email"
                required
                placeholder="Contact Email *"
                value={companyForm.contactEmail}
                onChange={(e) => setCompanyForm((p) => ({ ...p, contactEmail: e.target.value }))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              />
              <input
                type="text"
                placeholder="Contact Phone"
                value={companyForm.contactPhone}
                onChange={(e) => setCompanyForm((p) => ({ ...p, contactPhone: e.target.value }))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              />
              <input
                type="text"
                placeholder="Website URL"
                value={companyForm.website}
                onChange={(e) => setCompanyForm((p) => ({ ...p, website: e.target.value }))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
              />
              <div className="sm:col-span-2">
                <input
                  type="text"
                  placeholder="Short description"
                  value={companyForm.description}
                  onChange={(e) => setCompanyForm((p) => ({ ...p, description: e.target.value }))}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                />
              </div>
              <button
                type="submit"
                disabled={creatingCompany}
                className="inline-flex items-center justify-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
              >
                {creatingCompany && <Loader2 className="h-4 w-4 animate-spin" />}
                Save &amp; Approve
              </button>
            </form>
          )}

          <div className="mt-4 flex flex-col gap-3 sm:flex-row">
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={companyQuery}
                onChange={(e) => setCompanyQuery(e.target.value)}
                placeholder="Search companies by name, industry, or location..."
                className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm"
              />
            </div>
            <select
              value={companyApprovalFilter}
              onChange={(e) => setCompanyApprovalFilter(e.target.value)}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700"
            >
              <option value="">All Approval States</option>
              <option value="PENDING">Pending Review</option>
              <option value="APPROVED">Approved</option>
              <option value="REJECTED">Rejected</option>
            </select>
          </div>

          {loading ? (
            <div className="mt-6 flex items-center gap-2 text-sm text-slate-500">
              <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
              <span>Loading companies...</span>
            </div>
          ) : companies.length === 0 ? (
            <p className="mt-6 text-sm text-slate-500">No companies match your current filter.</p>
          ) : (
            <div className="mt-5 overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-500">
                    <th className="py-2.5 pr-3">Company</th>
                    <th className="py-2.5 pr-3">Approval</th>
                    <th className="py-2.5 pr-3">State</th>
                    <th className="py-2.5 pr-3">Activity</th>
                    <th className="py-2.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {companies.map((c) => (
                    <tr key={c.id}>
                      <td className="py-3 pr-3">
                        <div className="font-semibold text-slate-900">{c.name}</div>
                        <div className="text-xs text-slate-500">
                          {[c.industry, c.location, c.contactEmail].filter(Boolean).join(' · ') ||
                            'No contact metadata'}
                        </div>
                        {c.moderationNote && (
                          <div className="mt-0.5 text-[11px] text-slate-500">
                            Note: {c.moderationNote}
                          </div>
                        )}
                      </td>
                      <td className="py-3 pr-3">
                        <span
                          className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                            APPROVAL_BADGES[c.approvalStatus] || 'bg-slate-100 text-slate-700'
                          }`}
                        >
                          {c.approvalStatus}
                        </span>
                      </td>
                      <td className="py-3 pr-3">
                        <span
                          className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                            c.active
                              ? 'bg-emerald-50 text-emerald-700'
                              : 'bg-rose-50 text-rose-700'
                          }`}
                        >
                          {c.active ? 'Active' : 'Suspended'}
                        </span>
                      </td>
                      <td className="py-3 pr-3 text-xs text-slate-600">
                        {c.recruitersCount} recruiters · {c.openJobsCount}/{c.jobsCount} open jobs
                      </td>
                      <td className="py-3 text-right">
                        <div className="flex flex-wrap justify-end gap-1.5">
                          {c.approvalStatus === 'PENDING' && (
                            <>
                              <button
                                type="button"
                                disabled={actionBusyKey === `approval-${c.id}`}
                                onClick={() => handleReviewCompany(c, 'APPROVED')}
                                className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-2.5 py-1 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                              >
                                <CheckCircle2 className="h-3.5 w-3.5" />
                                Approve
                              </button>
                              <button
                                type="button"
                                disabled={actionBusyKey === `approval-${c.id}`}
                                onClick={() => handleReviewCompany(c, 'REJECTED')}
                                className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-50"
                              >
                                <XCircle className="h-3.5 w-3.5" />
                                Reject
                              </button>
                            </>
                          )}
                          {c.approvalStatus === 'APPROVED' && (
                            <button
                              type="button"
                              disabled={actionBusyKey === `status-${c.id}`}
                              onClick={() => handleToggleCompanyStatus(c)}
                              className={`rounded-lg border px-2.5 py-1 text-xs font-semibold ${
                                c.active
                                  ? 'border-rose-200 bg-rose-50 text-rose-700 hover:bg-rose-100'
                                  : 'border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
                              }`}
                            >
                              {c.active ? 'Suspend' : 'Reactivate'}
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* Job Moderation Queue */}
        <section className="mt-8 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
            <div>
              <h2 className="text-lg font-semibold text-slate-900">
                Job Moderation &amp; Reported Listings
              </h2>
              <p className="text-xs text-slate-500">
                Inspect user-reported vacancies, hide inappropriate postings from public discovery,
                or clear resolved flags.
              </p>
            </div>
            <label className="inline-flex items-center gap-2 text-xs font-semibold text-slate-700">
              <input
                type="checkbox"
                checked={reportedOnly}
                onChange={(e) => setReportedOnly(e.target.checked)}
                className="rounded border-slate-300 text-indigo-600"
              />
              Reported Jobs Only
            </label>
          </div>

          <div className="mt-4 flex flex-col gap-3 sm:flex-row">
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={jobQuery}
                onChange={(e) => setJobQuery(e.target.value)}
                placeholder="Search jobs by title or company..."
                className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm"
              />
            </div>
            <select
              value={jobModerationFilter}
              onChange={(e) => setJobModerationFilter(e.target.value)}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-700"
            >
              <option value="">All Moderation States</option>
              <option value="FLAGGED">Flagged</option>
              <option value="HIDDEN_BY_ADMIN">Hidden by Admin</option>
              <option value="CLEAR">Clear</option>
            </select>
          </div>

          {moderatedJobs.length === 0 ? (
            <p className="mt-6 text-sm text-slate-500">No job openings match the moderation filter.</p>
          ) : (
            <div className="mt-5 overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-500">
                    <th className="py-2.5 pr-3">Job / Company</th>
                    <th className="py-2.5 pr-3">Status</th>
                    <th className="py-2.5 pr-3">Moderation</th>
                    <th className="py-2.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {moderatedJobs.map((job) => (
                    <tr key={job.id}>
                      <td className="py-3 pr-3">
                        <div className="font-semibold text-slate-900">{job.title}</div>
                        <div className="text-xs text-slate-500">
                          {job.companyName} · {job.location} · Recruiter: {job.recruiterName}
                        </div>
                        {job.reported && job.reportReason && (
                          <div className="mt-1 inline-flex items-center gap-1 rounded-md bg-amber-50 px-2 py-0.5 text-[11px] font-medium text-amber-800">
                            <Flag className="h-3 w-3" />
                            Report: {job.reportReason}
                          </div>
                        )}
                      </td>
                      <td className="py-3 pr-3 text-xs font-semibold text-slate-700">
                        {job.status} ({job.applicationCount} apps)
                      </td>
                      <td className="py-3 pr-3">
                        <span
                          className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                            MODERATION_BADGES[job.moderationStatus] || 'bg-slate-100 text-slate-700'
                          }`}
                        >
                          {job.moderationStatus}
                        </span>
                      </td>
                      <td className="py-3 text-right">
                        <div className="flex flex-wrap justify-end gap-1.5">
                          {job.moderationStatus !== 'HIDDEN_BY_ADMIN' ? (
                            <button
                              type="button"
                              disabled={actionBusyKey === `job-${job.id}`}
                              onClick={() => handleModerateJob(job, 'HIDDEN_BY_ADMIN')}
                              className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                            >
                              <EyeOff className="h-3.5 w-3.5" />
                              Hide Job
                            </button>
                          ) : (
                            <button
                              type="button"
                              disabled={actionBusyKey === `job-${job.id}`}
                              onClick={() => handleModerateJob(job, 'CLEAR')}
                              className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                            >
                              <Eye className="h-3.5 w-3.5" />
                              Restore
                            </button>
                          )}
                          {job.moderationStatus === 'FLAGGED' && (
                            <button
                              type="button"
                              disabled={actionBusyKey === `job-${job.id}`}
                              onClick={() => handleModerateJob(job, 'CLEAR')}
                              className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                            >
                              Clear Flag
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        {/* Recent Audit Events */}
        {overview?.recentAuditEvents?.length > 0 && (
          <section className="mt-8 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold text-slate-900">Recent Platform Activity</h2>
              <Link
                to="/admin/audit-logs"
                className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
              >
                View Full Audit History →
              </Link>
            </div>
            <div className="mt-4 divide-y divide-slate-100">
              {overview.recentAuditEvents.map((evt) => (
                <div
                  key={evt.id}
                  className="flex flex-col justify-between gap-1 py-2.5 text-sm sm:flex-row sm:items-center"
                >
                  <div>
                    <span className="font-semibold text-slate-800">{evt.action}</span>{' '}
                    <span className="text-slate-600">— {evt.summary}</span>
                  </div>
                  <div className="shrink-0 text-xs text-slate-500">
                    {evt.actorEmail} · {formatDateTime(evt.createdAt)}
                  </div>
                </div>
              ))}
            </div>
          </section>
        )}
      </main>

      <Footer />
    </div>
  );
}
