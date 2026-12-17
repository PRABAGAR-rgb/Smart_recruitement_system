import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  Archive,
  ArrowLeft,
  ArrowUpDown,
  Briefcase,
  Building2,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Edit3,
  Eye,
  FilePlus2,
  Loader2,
  PauseCircle,
  PlayCircle,
  Search,
  Send,
  Trash2,
  Users,
  XCircle,
} from 'lucide-react';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import { governanceApi } from '../../api/governanceApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import { extractApiError } from '../../utils/apiError';
import { formatDate, formatEnumLabel, formatJobStatusLabel, getJobStatusBadge } from '../../utils/formatters';

export default function CompanyJobsDashboardPage() {
  const [dashboard, setDashboard] = useState(null);
  const [pageData, setPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalItems: 0,
    totalPages: 1,
  });
  const [filters, setFilters] = useState({
    query: '',
    status: '',
    department: '',
    employmentType: '',
    workMode: '',
    sortBy: 'createdAt',
    sortDir: 'desc',
    page: 0,
    size: 10,
  });
  const [loadingDashboard, setLoadingDashboard] = useState(true);
  const [loadingTable, setLoadingTable] = useState(true);
  const [busyJobId, setBusyJobId] = useState(null);
  const [confirmAction, setConfirmAction] = useState(null);
  const [pendingJobs, setPendingJobs] = useState([]);
  const [loadingPending, setLoadingPending] = useState(true);
  const [reviewModal, setReviewModal] = useState(null);
  const [reviewComment, setReviewComment] = useState('');
  const [submittingReview, setSubmittingReview] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoadingDashboard(true);
    try {
      const res = await governanceApi.getCompanyJobDashboard();
      setDashboard(res?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load company job summary.').message);
    } finally {
      setLoadingDashboard(false);
    }
  }, []);

  const loadJobsTable = useCallback(async (activeFilters) => {
    setLoadingTable(true);
    try {
      const res = await governanceApi.listCompanyJobs(activeFilters);
      if (res?.data) {
        setPageData(res.data);
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to load company jobs list.').message);
    } finally {
      setLoadingTable(false);
    }
  }, []);

  const loadPendingJobs = useCallback(async () => {
    setLoadingPending(true);
    try {
      const res = await recruitmentApi.listPendingApprovalJobs();
      setPendingJobs(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load pending approval queue.').message);
    } finally {
      setLoadingPending(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
    loadPendingJobs();
  }, [loadDashboard, loadPendingJobs]);

  useEffect(() => {
    loadJobsTable(filters);
  }, [filters, loadJobsTable]);

  const refreshAll = async () => {
    await Promise.all([loadDashboard(), loadPendingJobs(), loadJobsTable(filters)]);
  };

  const handleReviewSubmit = async (e) => {
    e.preventDefault();
    if (!reviewModal?.job) return;
    if (reviewModal.mode === 'changes' && !reviewComment.trim()) {
      setError('Please enter a comment explaining the requested changes.');
      return;
    }
    setError('');
    setNotice('');
    setSubmittingReview(true);
    try {
      if (reviewModal.mode === 'approve') {
        await recruitmentApi.approveAndPublishCompanyJob(reviewModal.job.id, reviewComment.trim());
        setNotice(`"${reviewModal.job.title}" approved and published for candidates.`);
      } else {
        await recruitmentApi.requestCompanyJobChanges(reviewModal.job.id, reviewComment.trim());
        setNotice(`Requested changes for "${reviewModal.job.title}" and notified the recruiter.`);
      }
      setReviewModal(null);
      setReviewComment('');
      await refreshAll();
    } catch (err) {
      setError(extractApiError(err, 'Unable to save review decision.').message);
    } finally {
      setSubmittingReview(false);
    }
  };

  const updateFilter = (key, value) => {
    setFilters((prev) => ({
      ...prev,
      [key]: value,
      page: key === 'page' ? value : 0,
    }));
  };

  const handleSort = (column) => {
    setFilters((prev) => ({
      ...prev,
      sortBy: column,
      sortDir: prev.sortBy === column && prev.sortDir === 'desc' ? 'asc' : 'desc',
      page: 0,
    }));
  };

  const runJobAction = async (type, job) => {
    setError('');
    setNotice('');
    setBusyJobId(job.id);
    try {
      if (type === 'publish') {
        await governanceApi.publishCompanyJob(job.id);
        setNotice(`"${job.title}" is now published and open for candidates.`);
      } else if (type === 'pause') {
        await governanceApi.pauseCompanyJob(job.id);
        setNotice(`Hiring paused for "${job.title}". Candidates can no longer apply.`);
      } else if (type === 'reopen') {
        await governanceApi.reopenCompanyJob(job.id);
        setNotice(`"${job.title}" has been reopened for applications.`);
      } else if (type === 'close') {
        await governanceApi.closeCompanyJob(job.id);
        setNotice(`"${job.title}" has been closed.`);
      } else if (type === 'delete') {
        await governanceApi.deleteCompanyDraftJob(job.id);
        setNotice(`Draft "${job.title}" has been deleted.`);
      }
      setConfirmAction(null);
      await refreshAll();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update job opening.').message);
      setConfirmAction(null);
    } finally {
      setBusyJobId(null);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8 sm:px-6 lg:px-8">
        {/* Header */}
        <div className="rounded-2xl bg-gradient-to-br from-[#1B433B] via-[#245B50] to-[#317869] p-7 text-white shadow-md">
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div>
              <Link
                to="/company/dashboard"
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-100 hover:text-white"
              >
                <ArrowLeft className="h-3.5 w-3.5" />
                Back to Company Hub
              </Link>
              <div className="mt-2 flex items-center gap-2">
                <Building2 className="h-5 w-5 text-emerald-200" />
                <span className="text-xs font-semibold uppercase tracking-wider text-emerald-100">
                  {dashboard?.company?.name || 'Company Workspace'}
                </span>
              </div>
              <h1 className="mt-1 text-2xl font-bold tracking-tight sm:text-3xl">
                Job Opening Management
              </h1>
              <p className="mt-1.5 max-w-2xl text-sm text-emerald-50/90">
                Create structured job requisitions, preview candidate listings, publish openings,
                pause or close hiring, and monitor application counts.
              </p>
            </div>

            <Link
              to="/company/jobs/new"
              className="inline-flex items-center gap-2 rounded-xl bg-white px-4 py-2.5 text-sm font-semibold text-[#1B433B] shadow-sm transition hover:bg-emerald-50"
            >
              <FilePlus2 className="h-4 w-4" />
              Create Job Opening
            </Link>
          </div>
        </div>

        {(error || notice) && (
          <div className="mt-6 space-y-2">
            {error && (
              <div
                role="alert"
                className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700"
              >
                <div className="flex items-start gap-2">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{error}</span>
                </div>
                <button
                  type="button"
                  onClick={refreshAll}
                  className="rounded-lg border border-rose-300 bg-white px-3 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                >
                  Retry
                </button>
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

        {/* KPI Cards */}
        <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-6">
          {[
            { label: 'Total Jobs', value: dashboard?.totalJobs, tone: 'text-slate-900' },
            { label: 'Published Jobs', value: dashboard?.publishedJobs, tone: 'text-emerald-700' },
            { label: 'Draft Jobs', value: dashboard?.draftJobs, tone: 'text-amber-700' },
            { label: 'Paused Jobs', value: dashboard?.pausedJobs, tone: 'text-orange-700' },
            { label: 'Closed Jobs', value: dashboard?.closedJobs, tone: 'text-slate-700' },
            { label: 'Total Applications', value: dashboard?.totalApplications, tone: 'text-indigo-700' },
          ].map((kpi) => (
            <div
              key={kpi.label}
              className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"
            >
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                {kpi.label}
              </p>
              <p className={`mt-2 text-2xl font-bold ${kpi.tone}`}>
                {loadingDashboard || kpi.value == null ? '—' : kpi.value}
              </p>
            </div>
          ))}
        </div>

        {/* Recently Created Jobs */}
        {dashboard?.recentlyCreatedJobs?.length > 0 && (
          <section className="mt-6 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2 text-slate-900">
                <Clock className="h-4 w-4 text-[#245B50]" />
                <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-700">
                  Recently Created Jobs
                </h2>
              </div>
              <span className="text-xs text-slate-500">
                Latest {dashboard.recentlyCreatedJobs.length} openings
              </span>
            </div>
            <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
              {dashboard.recentlyCreatedJobs.map((recent) => (
                <Link
                  key={recent.id}
                  to={`/company/jobs/${recent.id}`}
                  className="group rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 transition hover:border-[#245B50]/40 hover:bg-white hover:shadow-xs"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span
                      className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getJobStatusBadge(
                        recent.status
                      )}`}
                    >
                      {formatEnumLabel(recent.status)}
                    </span>
                    <span className="text-xs font-medium text-slate-500">
                      {recent.applicationCount} apps
                    </span>
                  </div>
                  <p className="mt-2 truncate text-sm font-semibold text-slate-900 group-hover:text-[#245B50]">
                    {recent.title}
                  </p>
                  <p className="mt-0.5 truncate text-xs text-slate-500">
                    {recent.department || 'General'} · {recent.location}
                  </p>
                </Link>
              ))}
            </div>
          </section>
        )}

        {/* Pending Approval Review Queue */}
        <section className="mt-6 rounded-2xl border border-indigo-200 bg-white p-5 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Pending Approval Review Queue ({pendingJobs.length})
              </h2>
              <p className="text-xs text-slate-500">
                Inspect submitted openings, preview candidate-facing listings, and approve or request changes.
              </p>
            </div>
          </div>

          {loadingPending ? (
            <div className="mt-4 flex items-center gap-2 text-sm text-slate-500">
              <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
              Loading pending approval openings...
            </div>
          ) : pendingJobs.length === 0 ? (
            <div className="mt-4 rounded-xl border border-dashed border-slate-200 py-6 text-center text-sm text-slate-500">
              No job openings are currently waiting for Company Admin approval.
            </div>
          ) : (
            <div className="mt-4 space-y-3">
              {pendingJobs.map((job) => (
                <div
                  key={job.id}
                  className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-slate-200 bg-slate-50/70 p-4"
                >
                  <div className="min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-semibold text-slate-900">{job.title}</span>
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${getJobStatusBadge(
                          job.status
                        )}`}
                      >
                        {formatJobStatusLabel(job.status)}
                      </span>
                    </div>
                    <p className="mt-1 text-xs text-slate-600">
                      {job.department || 'General'} · {job.location} · Submitted{' '}
                      {formatDate(job.submittedForApprovalAt || job.updatedAt)}
                      {job.submittedByName ? ` by ${job.submittedByName}` : ''}
                    </p>
                    <p className="mt-1 text-xs text-slate-500">
                      Documents: {job.requiredDocuments?.length ? job.requiredDocuments.join(', ') : 'Resume (PDF)'}
                      {job.screeningQuestions?.length
                        ? ` · ${job.screeningQuestions.length} screening question(s)`
                        : ''}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <Link
                      to={`/company/jobs/${job.id}/preview`}
                      className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <Eye className="h-3.5 w-3.5" />
                      Preview
                    </Link>
                    <button
                      type="button"
                      onClick={() => {
                        setReviewComment('');
                        setReviewModal({ mode: 'changes', job });
                      }}
                      className="inline-flex items-center gap-1 rounded-xl border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                    >
                      <XCircle className="h-3.5 w-3.5" />
                      Request Changes
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setReviewComment('');
                        setReviewModal({ mode: 'approve', job });
                      }}
                      className="inline-flex items-center gap-1 rounded-xl bg-[#245B50] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1b463d]"
                    >
                      <CheckCircle2 className="h-3.5 w-3.5" />
                      Approve &amp; Publish
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        {/* Search, Filter & Sort Toolbar */}
        <section className="mt-6 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-6">
            <div className="lg:col-span-2">
              <label className="block text-xs font-medium text-slate-600">Search Jobs</label>
              <div className="relative mt-1">
                <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <input
                  type="text"
                  value={filters.query}
                  onChange={(e) => updateFilter('query', e.target.value)}
                  placeholder="Title, department, skill, location..."
                  className="w-full rounded-xl border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-[#245B50] focus:outline-none"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-600">Status</label>
              <select
                value={filters.status}
                onChange={(e) => updateFilter('status', e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="">All Statuses</option>
                <option value="PENDING_APPROVAL">Pending Approval</option>
                <option value="CHANGES_REQUESTED">Changes Requested</option>
                <option value="OPEN">Published (Open)</option>
                <option value="DRAFT">Draft</option>
                <option value="PAUSED">Paused</option>
                <option value="CLOSED">Closed</option>
                <option value="ARCHIVED">Archived</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-600">Department</label>
              <select
                value={filters.department}
                onChange={(e) => updateFilter('department', e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="">All Departments</option>
                {(dashboard?.availableDepartments || []).map((dept) => (
                  <option key={dept} value={dept}>
                    {dept}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-600">Employment Type</label>
              <select
                value={filters.employmentType}
                onChange={(e) => updateFilter('employmentType', e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="">All Types</option>
                <option value="FULL_TIME">Full-Time</option>
                <option value="PART_TIME">Part-Time</option>
                <option value="INTERNSHIP">Internship</option>
                <option value="CONTRACT">Contract</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-600">Work Mode</label>
              <select
                value={filters.workMode}
                onChange={(e) => updateFilter('workMode', e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              >
                <option value="">All Modes</option>
                <option value="ONSITE">Onsite</option>
                <option value="HYBRID">Hybrid</option>
                <option value="REMOTE">Remote</option>
              </select>
            </div>
          </div>
        </section>

        {/* Job Table */}
        <section className="mt-6 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-600">
                <tr>
                  {[
                    { key: 'title', label: 'Job Title' },
                    { key: 'department', label: 'Department' },
                    { key: 'employmentType', label: 'Employment Type' },
                    { key: 'location', label: 'Location' },
                    { key: 'vacancies', label: 'Vacancies' },
                    { key: 'applications', label: 'Applications' },
                    { key: 'status', label: 'Status' },
                    { key: 'publishedAt', label: 'Published Date' },
                    { key: 'deadline', label: 'Deadline' },
                  ].map((col) => (
                    <th key={col.key} className="px-4 py-3.5 whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => handleSort(col.key)}
                        className="inline-flex items-center gap-1 hover:text-slate-900"
                      >
                        {col.label}
                        <ArrowUpDown className="h-3 w-3 text-slate-400" />
                      </button>
                    </th>
                  ))}
                  <th className="px-4 py-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {loadingTable ? (
                  <tr>
                    <td colSpan={10} className="px-6 py-12 text-center text-slate-500">
                      <Loader2 className="mx-auto h-6 w-6 animate-spin text-[#245B50]" />
                      <p className="mt-2 text-xs">Loading job openings...</p>
                    </td>
                  </tr>
                ) : pageData.items.length === 0 ? (
                  <tr>
                    <td colSpan={10} className="px-6 py-12 text-center text-slate-500">
                      <Briefcase className="mx-auto h-8 w-8 text-slate-300" />
                      <p className="mt-2 font-medium text-slate-700">No job openings found</p>
                      <p className="mt-1 text-xs">
                        Adjust your filters or create a new job opening for your company.
                      </p>
                    </td>
                  </tr>
                ) : (
                  pageData.items.map((job) => {
                    const isBusy = busyJobId === job.id;
                    return (
                      <tr key={job.id} className="hover:bg-slate-50/70">
                        <td className="px-4 py-3.5">
                          <Link
                            to={`/company/jobs/${job.id}`}
                            className="font-semibold text-slate-900 hover:text-[#245B50]"
                          >
                            {job.title}
                          </Link>
                          <p className="text-xs text-slate-500">
                            {formatEnumLabel(job.workMode)}
                            {job.jobCategory ? ` · ${job.jobCategory}` : ''}
                          </p>
                        </td>
                        <td className="px-4 py-3.5 text-slate-700">{job.department || '—'}</td>
                        <td className="px-4 py-3.5 whitespace-nowrap text-slate-700">
                          {formatEnumLabel(job.employmentType)}
                        </td>
                        <td className="px-4 py-3.5 text-slate-700">{job.location}</td>
                        <td className="px-4 py-3.5 font-medium text-slate-800">
                          {job.vacancies ?? 1}
                        </td>
                        <td className="px-4 py-3.5">
                          <Link
                            to={`/manage/jobs/${job.id}/applications`}
                            className="inline-flex items-center gap-1 rounded-lg bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                          >
                            <Users className="h-3.5 w-3.5" />
                            {job.applicationCount}
                          </Link>
                        </td>
                        <td className="px-4 py-3.5">
                          <span
                            className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getJobStatusBadge(
                              job.status
                            )}`}
                          >
                            {formatEnumLabel(job.status)}
                          </span>
                        </td>
                        <td className="px-4 py-3.5 whitespace-nowrap text-xs text-slate-600">
                          {job.publishedAt ? formatDate(job.publishedAt) : 'Not published'}
                        </td>
                        <td className="px-4 py-3.5 whitespace-nowrap text-xs text-slate-600">
                          {job.applicationDeadline ? formatDate(job.applicationDeadline) : 'Open-ended'}
                        </td>
                        <td className="px-4 py-3.5">
                          <div className="flex flex-wrap items-center justify-end gap-1.5">
                            <Link
                              to={`/company/jobs/${job.id}`}
                              title="View Details"
                              className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
                            >
                              <Briefcase className="h-3.5 w-3.5" />
                            </Link>
                            <Link
                              to={`/company/jobs/${job.id}/preview`}
                              title="Preview Job"
                              className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
                            >
                              <Eye className="h-3.5 w-3.5" />
                            </Link>
                            {job.status !== 'ARCHIVED' && (
                              <Link
                                to={`/company/jobs/${job.id}/edit`}
                                title="Edit Job"
                                className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
                              >
                                <Edit3 className="h-3.5 w-3.5" />
                              </Link>
                            )}
                            {job.status === 'DRAFT' && (
                              <button
                                type="button"
                                disabled={isBusy}
                                title="Publish Job"
                                onClick={() => setConfirmAction({ type: 'publish', job })}
                                className="rounded-lg border border-emerald-200 bg-emerald-50 p-1.5 text-emerald-700 hover:bg-emerald-100"
                              >
                                <Send className="h-3.5 w-3.5" />
                              </button>
                            )}
                            {job.status === 'OPEN' && (
                              <button
                                type="button"
                                disabled={isBusy}
                                title="Pause Hiring"
                                onClick={() => runJobAction('pause', job)}
                                className="rounded-lg border border-orange-200 bg-orange-50 p-1.5 text-orange-700 hover:bg-orange-100"
                              >
                                <PauseCircle className="h-3.5 w-3.5" />
                              </button>
                            )}
                            {(job.status === 'PAUSED' || job.status === 'CLOSED') && (
                              <button
                                type="button"
                                disabled={isBusy}
                                title="Reopen Job"
                                onClick={() => runJobAction('reopen', job)}
                                className="rounded-lg border border-emerald-200 bg-emerald-50 p-1.5 text-emerald-700 hover:bg-emerald-100"
                              >
                                <PlayCircle className="h-3.5 w-3.5" />
                              </button>
                            )}
                            {(job.status === 'OPEN' || job.status === 'PAUSED' || job.status === 'DRAFT') && (
                              <button
                                type="button"
                                disabled={isBusy}
                                title="Close Job"
                                onClick={() => setConfirmAction({ type: 'close', job })}
                                className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-100"
                              >
                                <XCircle className="h-3.5 w-3.5" />
                              </button>
                            )}
                            {job.status === 'DRAFT' && job.applicationCount === 0 && (
                              <button
                                type="button"
                                disabled={isBusy}
                                title="Delete Draft"
                                onClick={() => setConfirmAction({ type: 'delete', job })}
                                className="rounded-lg border border-rose-200 bg-rose-50 p-1.5 text-rose-700 hover:bg-rose-100"
                              >
                                <Trash2 className="h-3.5 w-3.5" />
                              </button>
                            )}
                          </div>
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>

          {/* Pagination */}
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-4 py-3 text-xs text-slate-600">
            <span>
              Showing page <strong>{pageData.page + 1}</strong> of{' '}
              <strong>{pageData.totalPages}</strong> ({pageData.totalItems} total jobs)
            </span>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={pageData.page <= 0}
                onClick={() => updateFilter('page', pageData.page - 1)}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
              >
                <ChevronLeft className="h-3.5 w-3.5" />
                Previous
              </button>
              <button
                type="button"
                disabled={pageData.page + 1 >= pageData.totalPages}
                onClick={() => updateFilter('page', pageData.page + 1)}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-300 bg-white px-3 py-1.5 font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-50"
              >
                Next
                <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        </section>

        {/* Confirmation Dialog */}
        {confirmAction && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
            <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
              <h3 className="text-lg font-bold text-slate-900">
                {confirmAction.type === 'publish' && 'Publish Job Opening?'}
                {confirmAction.type === 'close' && 'Close Job Opening?'}
                {confirmAction.type === 'delete' && 'Delete Draft Job?'}
              </h3>
              <p className="mt-2 text-sm text-slate-600">
                {confirmAction.type === 'publish' &&
                  `Publishing "${confirmAction.job.title}" makes it live on the Candidate Job Search page so candidates can apply.`}
                {confirmAction.type === 'close' &&
                  `Closing "${confirmAction.job.title}" stops new candidate applications and hides it from Candidate Job Search. You can reopen it later if needed.`}
                {confirmAction.type === 'delete' &&
                  `Permanently delete draft "${confirmAction.job.title}"? This action cannot be undone.`}
              </p>
              <div className="mt-5 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setConfirmAction(null)}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  disabled={busyJobId === confirmAction.job.id}
                  onClick={() => runJobAction(confirmAction.type, confirmAction.job)}
                  className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold text-white ${
                    confirmAction.type === 'delete'
                      ? 'bg-rose-600 hover:bg-rose-700'
                      : confirmAction.type === 'publish'
                        ? 'bg-[#245B50] hover:bg-[#1b463d]'
                        : 'bg-slate-800 hover:bg-slate-900'
                  }`}
                >
                  {busyJobId === confirmAction.job.id && (
                    <Loader2 className="h-4 w-4 animate-spin" />
                  )}
                  {confirmAction.type === 'publish' && 'Publish Job'}
                  {confirmAction.type === 'close' && 'Close Job'}
                  {confirmAction.type === 'delete' && 'Delete Draft'}
                </button>
              </div>
            </div>
          </div>
        )}
        {reviewModal && (
          <div
            className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-sm"
            role="dialog"
            aria-modal="true"
            aria-labelledby="job-review-modal-title"
          >
            <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl">
              <h3 id="job-review-modal-title" className="text-lg font-bold text-slate-900">
                {reviewModal.mode === 'approve' ? 'Approve & Publish Opening' : 'Request Changes'}
              </h3>
              <p className="mt-1 text-sm text-slate-600">
                {reviewModal.mode === 'approve'
                  ? `Publish "${reviewModal.job.title}" so candidates can view and apply immediately.`
                  : `Return "${reviewModal.job.title}" to the recruiter with required feedback.`}
              </p>
              <form onSubmit={handleReviewSubmit} className="mt-4 space-y-4">
                <div>
                  <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                    {reviewModal.mode === 'approve' ? 'Approval Note (Optional)' : 'Requested Changes Comment *'}
                  </label>
                  <textarea
                    rows={3}
                    required={reviewModal.mode === 'changes'}
                    value={reviewComment}
                    onChange={(e) => setReviewComment(e.target.value)}
                    placeholder={
                      reviewModal.mode === 'approve'
                        ? 'Optional note for the recruiter...'
                        : 'Explain what needs to be updated before publishing...'
                    }
                    className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-800 focus:border-[#245B50] focus:outline-none"
                  />
                </div>
                <div className="flex justify-end gap-2">
                  <button
                    type="button"
                    disabled={submittingReview}
                    onClick={() => setReviewModal(null)}
                    className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={submittingReview}
                    className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold text-white disabled:opacity-60 ${
                      reviewModal.mode === 'approve'
                        ? 'bg-[#245B50] hover:bg-[#1b463d]'
                        : 'bg-rose-600 hover:bg-rose-700'
                    }`}
                  >
                    {submittingReview && <Loader2 className="h-4 w-4 animate-spin" />}
                    {reviewModal.mode === 'approve' ? 'Approve & Publish' : 'Send Change Request'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
