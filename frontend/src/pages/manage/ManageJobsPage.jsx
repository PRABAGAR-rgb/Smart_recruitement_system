import {
  AlertCircle,
  Archive,
  Briefcase,
  CheckCircle2,
  Copy,
  Edit3,
  Eye,
  Globe,
  Loader2,
  Lock,
  PauseCircle,
  PlayCircle,
  Plus,
  RefreshCw,
  Search,
  Send,
  UserCheck,
  Users,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import CompanyJobPreviewContent from '../../components/company/CompanyJobPreviewContent';
import RecruiterJobFormModal from '../../components/manage/RecruiterJobFormModal';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import {
  formatDate,
  formatEnumLabel,
  formatJobStatusLabel,
  formatSalaryRange,
  getJobStatusBadge,
} from '../../utils/formatters';

const STATUS_TABS = [
  { value: '', label: 'All' },
  { value: 'DRAFT', label: 'Draft' },
  { value: 'PENDING_APPROVAL', label: 'Pending Approval' },
  { value: 'CHANGES_REQUESTED', label: 'Changes Requested' },
  { value: 'OPEN', label: 'Published' },
  { value: 'PAUSED', label: 'Paused' },
  { value: 'FILLED', label: 'Filled' },
  { value: 'CLOSED', label: 'Closed' },
  { value: 'ARCHIVED', label: 'Archived' },
];

export default function ManageJobsPage() {
  const { user } = useAuth();
  const isPlatformAdmin = user?.role === 'SUPER_ADMIN' || user?.role === 'ADMIN';
  const isCompanyAdmin = user?.role === 'COMPANY_ADMIN';
  const canPickOwnerRecruiter = isPlatformAdmin || isCompanyAdmin;
  const canApprovePublish = isPlatformAdmin || isCompanyAdmin;

  const [allJobs, setAllJobs] = useState([]);
  const [teamOptions, setTeamOptions] = useState({
    companyName: '',
    recruiters: [],
    interviewers: [],
  });

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [departmentFilter, setDepartmentFilter] = useState('');
  const [employmentFilter, setEmploymentFilter] = useState('');
  const [workModeFilter, setWorkModeFilter] = useState('');

  const [loading, setLoading] = useState(true);
  const [busyJobId, setBusyJobId] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [modalOpen, setModalOpen] = useState(false);
  const [editingJob, setEditingJob] = useState(null);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState('');
  const [formFieldErrors, setFormFieldErrors] = useState({});

  const [previewJob, setPreviewJob] = useState(null);
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [confirmState, setConfirmState] = useState(null);

  const loadJobs = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.listManagedJobs();
      setAllJobs(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load job openings.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadJobs();
  }, [loadJobs]);

  useEffect(() => {
    recruitmentApi
      .getManagedTeamOptions()
      .then((res) => {
        if (res?.data) {
          setTeamOptions(res.data);
        }
      })
      .catch(() => {});
  }, []);

  const departments = useMemo(() => {
    const set = new Set();
    allJobs.forEach((job) => {
      if (job.department && job.department.trim()) {
        set.add(job.department.trim());
      }
    });
    return Array.from(set).sort((a, b) => a.localeCompare(b));
  }, [allJobs]);

  const statusCounts = useMemo(() => {
    const counts = { '': allJobs.length };
    STATUS_TABS.forEach((tab) => {
      if (tab.value) counts[tab.value] = 0;
    });
    allJobs.forEach((job) => {
      counts[job.status] = (counts[job.status] || 0) + 1;
    });
    return counts;
  }, [allJobs]);

  const filteredJobs = useMemo(() => {
    const q = search.trim().toLowerCase();
    return allJobs.filter((job) => {
      if (statusFilter && job.status !== statusFilter) return false;
      if (departmentFilter && (job.department || '').toLowerCase() !== departmentFilter.toLowerCase()) {
        return false;
      }
      if (employmentFilter && job.employmentType !== employmentFilter) return false;
      if (workModeFilter && job.workMode !== workModeFilter) return false;
      if (q) {
        const haystack = [
          job.title,
          job.department,
          job.location,
          job.hiringManager,
          job.recruiterName,
          job.company?.name,
          ...(job.requiredSkills || []),
          ...(job.preferredSkills || []),
        ]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        if (!haystack.includes(q)) return false;
      }
      return true;
    });
  }, [allJobs, search, statusFilter, departmentFilter, employmentFilter, workModeFilter]);

  const hasActiveFilters = Boolean(
    search.trim() || statusFilter || departmentFilter || employmentFilter || workModeFilter
  );

  const resetFilters = () => {
    setSearch('');
    setStatusFilter('');
    setDepartmentFilter('');
    setEmploymentFilter('');
    setWorkModeFilter('');
  };

  const openCreateModal = () => {
    setEditingJob(null);
    setFormError('');
    setFormFieldErrors({});
    setModalOpen(true);
  };

  const openEditModal = (job) => {
    setEditingJob(job);
    setFormError('');
    setFormFieldErrors({});
    setModalOpen(true);
  };

  const handleSaveJob = async (payload, intent) => {
    setFormError('');
    setFormFieldErrors({});
    setError('');
    setNotice('');
    setSaving(true);
    try {
      if (editingJob) {
        const res = await recruitmentApi.updateJob(editingJob.id, payload);
        const updated = res?.data;
        if (intent === 'publish') {
          setNotice(`"${updated?.title || payload.title}" updated and published.`);
        } else if (intent === 'approval') {
          setNotice(`"${updated?.title || payload.title}" submitted for approval.`);
        } else {
          setNotice(`"${updated?.title || payload.title}" changes saved.`);
        }
      } else {
        const res = await recruitmentApi.createJob(payload);
        const created = res?.data;
        if (intent === 'publish') {
          setNotice(`Job opening "${created?.title || payload.title}" created and published.`);
        } else if (intent === 'approval') {
          setNotice(`Job opening "${created?.title || payload.title}" submitted for approval.`);
        } else {
          setNotice(`Draft "${created?.title || payload.title}" saved.`);
        }
      }
      setModalOpen(false);
      await loadJobs();
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to save job opening.');
      setFormError(parsed.message);
      setFormFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSaving(false);
    }
  };

  const handleOpenPreview = async (jobId) => {
    setError('');
    setLoadingPreview(true);
    try {
      const res = await recruitmentApi.previewManagedJob(jobId);
      setPreviewJob(res?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load candidate preview.').message);
    } finally {
      setLoadingPreview(false);
    }
  };

  const executeTransition = async (job, action) => {
    setError('');
    setNotice('');
    setBusyJobId(job.id);
    try {
      if (action === 'submit-approval') {
        await recruitmentApi.submitJobForApproval(job.id);
        setNotice(`"${job.title}" moved to Pending Approval.`);
      } else if (action === 'publish') {
        await recruitmentApi.publishJob(job.id);
        setNotice(`"${job.title}" is now Published and visible to candidates.`);
      } else if (action === 'pause') {
        await recruitmentApi.pauseJob(job.id);
        setNotice(`"${job.title}" has been Paused.`);
      } else if (action === 'reopen') {
        await recruitmentApi.reopenJob(job.id);
        setNotice(`"${job.title}" is Published again.`);
      } else if (action === 'fill') {
        await recruitmentApi.markJobFilled(job.id);
        setNotice(`"${job.title}" marked as Filled.`);
      } else if (action === 'close') {
        await recruitmentApi.closeJob(job.id);
        setNotice(`"${job.title}" has been Closed.`);
      } else if (action === 'archive') {
        await recruitmentApi.archiveJob(job.id);
        setNotice(`"${job.title}" has been Archived.`);
      } else if (action === 'duplicate') {
        const res = await recruitmentApi.duplicateJob(job.id);
        const duplicated = res?.data;
        setNotice(
          `Duplicated "${job.title}" into new Draft "${duplicated?.title || `${job.title} (Copy)`}".`
        );
      }
      setConfirmState(null);
      if (previewJob && previewJob.id === job.id) {
        setPreviewJob(null);
      }
      await loadJobs();
    } catch (err) {
      setError(extractApiError(err, `Unable to complete ${action} action.`).message);
      setConfirmState(null);
    } finally {
      setBusyJobId(null);
    }
  };

  const requestTransition = (job, action) => {
    if (action === 'close' || action === 'archive') {
      setConfirmState({ job, action });
      return;
    }
    executeTransition(job, action);
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        {/* Header */}
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              {isPlatformAdmin
                ? 'All Job Openings (Super Admin)'
                : isCompanyAdmin
                  ? 'Company Job Openings'
                  : 'Jobs & Openings Management'}
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Create guided openings, preview candidate listings, track approval &amp; hiring states,
              duplicate drafts, and review applicants.
            </p>
          </div>
          <button
            type="button"
            onClick={openCreateModal}
            className="inline-flex items-center gap-2 self-start rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700"
          >
            <Plus className="h-4 w-4" />
            New Job Opening
          </button>
        </div>

        {/* Feedback Banners */}
        {(error || notice) && (
          <div className="mt-6 space-y-2" aria-live="polite">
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
                  onClick={loadJobs}
                  className="inline-flex items-center gap-1 rounded-lg border border-rose-300 bg-white px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                >
                  <RefreshCw className="h-3.5 w-3.5" />
                  Retry
                </button>
              </div>
            )}
            {notice && (
              <div
                role="status"
                className="flex items-center justify-between gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700"
              >
                <div className="flex items-start gap-2">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{notice}</span>
                </div>
                <button
                  type="button"
                  onClick={() => setNotice('')}
                  aria-label="Dismiss notification"
                  className="rounded p-1 text-emerald-600 hover:bg-emerald-100"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            )}
          </div>
        )}

        {/* Status Quick Tabs */}
        <div
          role="tablist"
          aria-label="Filter jobs by status"
          className="mt-6 flex flex-wrap gap-2"
        >
          {STATUS_TABS.map((tab) => {
            const selected = statusFilter === tab.value;
            return (
              <button
                key={tab.value || 'ALL'}
                type="button"
                role="tab"
                aria-selected={selected}
                onClick={() => setStatusFilter(tab.value)}
                className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-semibold transition ${
                  selected
                    ? 'border-indigo-600 bg-indigo-600 text-white shadow-xs'
                    : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                <span>{tab.label}</span>
                <span
                  className={`rounded-full px-1.5 py-0.2 text-[11px] ${
                    selected ? 'bg-white/20 text-white' : 'bg-slate-100 text-slate-600'
                  }`}
                >
                  {statusCounts[tab.value] ?? 0}
                </span>
              </button>
            );
          })}
        </div>

        {/* Search & Attribute Filters */}
        <div className="mt-4 grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm lg:grid-cols-12">
          <div className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 lg:col-span-5">
            <Search className="h-4 w-4 shrink-0 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              aria-label="Search job openings"
              placeholder="Search by title, skill, location, department, or hiring manager..."
              className="w-full bg-transparent text-sm focus:outline-none"
            />
          </div>
          <select
            value={departmentFilter}
            onChange={(e) => setDepartmentFilter(e.target.value)}
            aria-label="Filter by department"
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-700 lg:col-span-2"
          >
            <option value="">All Departments</option>
            {departments.map((dept) => (
              <option key={dept} value={dept}>
                {dept}
              </option>
            ))}
          </select>
          <select
            value={employmentFilter}
            onChange={(e) => setEmploymentFilter(e.target.value)}
            aria-label="Filter by employment type"
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-700 lg:col-span-2"
          >
            <option value="">All Types</option>
            <option value="FULL_TIME">Full Time</option>
            <option value="PART_TIME">Part Time</option>
            <option value="CONTRACT">Contract</option>
            <option value="INTERNSHIP">Internship</option>
          </select>
          <select
            value={workModeFilter}
            onChange={(e) => setWorkModeFilter(e.target.value)}
            aria-label="Filter by work mode"
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm text-slate-700 lg:col-span-2"
          >
            <option value="">All Work Modes</option>
            <option value="ONSITE">Onsite</option>
            <option value="REMOTE">Remote</option>
            <option value="HYBRID">Hybrid</option>
          </select>
          <button
            type="button"
            disabled={!hasActiveFilters}
            onClick={resetFilters}
            className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-40 lg:col-span-1"
          >
            Reset
          </button>
        </div>

        {/* Jobs List / Loading / Empty States */}
        <div className="mt-6 space-y-4">
          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading job openings...
            </div>
          ) : allJobs.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-16 text-center shadow-xs">
              <Briefcase className="mx-auto h-11 w-11 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">No job openings yet</h2>
              <p className="mt-1 text-sm text-slate-600">
                Create your first opening using the guided form to start collecting applications.
              </p>
              <button
                type="button"
                onClick={openCreateModal}
                className="mt-5 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                <Plus className="h-4 w-4" />
                New Job Opening
              </button>
            </div>
          ) : filteredJobs.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center shadow-xs">
              <Search className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">No matching openings</h2>
              <p className="mt-1 text-sm text-slate-600">
                Adjust your search keywords or clear active filters to inspect other openings.
              </p>
              <button
                type="button"
                onClick={resetFilters}
                className="mt-4 rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Clear All Filters
              </button>
            </div>
          ) : (
            filteredJobs.map((job) => {
              const busy = busyJobId === job.id;
              const salaryText = formatSalaryRange(
                job.minSalary,
                job.maxSalary,
                job.currency || 'USD',
                job.salaryPeriod || 'ANNUAL'
              );
              return (
                <article
                  key={job.id}
                  className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-slate-300"
                >
                  <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-start">
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2.5">
                        <h2 className="text-lg font-semibold text-slate-900">{job.title}</h2>
                        <span
                          className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getJobStatusBadge(
                            job.status
                          )}`}
                        >
                          {formatJobStatusLabel(job.status)}
                        </span>
                        {job.vacancies != null && (
                          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700">
                            Headcount: {job.vacancies}
                          </span>
                        )}
                      </div>

                      <p className="mt-1.5 text-sm text-slate-600">
                        {job.company?.name}
                        {job.department ? ` · ${job.department}` : ''} · {job.location} ·{' '}
                        {formatEnumLabel(job.employmentType)} · {formatEnumLabel(job.workMode)}
                      </p>

                      <div className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-500">
                        <span>
                          Owner: <strong className="text-slate-700">{job.recruiterName}</strong>
                        </span>
                        {job.hiringManager && (
                          <span>
                            Hiring Manager:{' '}
                            <strong className="text-slate-700">{job.hiringManager}</strong>
                          </span>
                        )}
                        <span>
                          Experience: {job.minExperience ?? 0}
                          {job.maxExperience != null ? `–${job.maxExperience}` : '+'} yrs
                        </span>
                        {salaryText && <span>Pay: {salaryText}</span>}
                      </div>

                      <div className="mt-1.5 flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-500">
                        <span>Created: {formatDate(job.createdAt)}</span>
                        {job.openingDate && <span>Opening: {formatDate(job.openingDate)}</span>}
                        {job.submittedForApprovalAt && (
                          <span>
                            Submitted: {formatDate(job.submittedForApprovalAt)}
                            {job.submittedByName ? ` by ${job.submittedByName}` : ''}
                          </span>
                        )}
                        {job.reviewedAt && (
                          <span>
                            Reviewed: {formatDate(job.reviewedAt)}
                            {job.reviewedByName ? ` by ${job.reviewedByName}` : ''}
                          </span>
                        )}
                        {job.publishedAt && <span>Published: {formatDate(job.publishedAt)}</span>}
                        {job.applicationDeadline && (
                          <span className="font-medium text-amber-700">
                            Deadline: {formatDate(job.applicationDeadline)}
                          </span>
                        )}
                      </div>

                      {job.status === 'CHANGES_REQUESTED' && job.reviewComments && (
                        <div className="mt-2.5 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800">
                          <span className="font-semibold">
                            Requested Changes{job.reviewedByName ? ` (${job.reviewedByName})` : ''}:
                          </span>{' '}
                          {job.reviewComments}
                        </div>
                      )}

                      {job.requiredSkills?.length > 0 && (
                        <div className="mt-3 flex flex-wrap gap-1.5">
                          {job.requiredSkills.map((skill) => (
                            <span
                              key={skill}
                              className="rounded-lg bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700"
                            >
                              {skill}
                            </span>
                          ))}
                        </div>
                      )}
                    </div>

                    {/* Action Controls */}
                    <div className="flex flex-wrap items-center gap-2 lg:max-w-md lg:justify-end">
                      <Link
                        to={`/manage/jobs/${job.id}/applications`}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 transition hover:bg-indigo-100"
                      >
                        <Users className="h-3.5 w-3.5" />
                        Applicants ({job.applicationCount})
                      </Link>

                      <button
                        type="button"
                        onClick={() => handleOpenPreview(job.id)}
                        className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <Eye className="h-3.5 w-3.5" />
                        Preview
                      </button>

                      {job.status !== 'ARCHIVED' && (
                        <button
                          type="button"
                          onClick={() => openEditModal(job)}
                          className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <Edit3 className="h-3.5 w-3.5" />
                          Edit
                        </button>
                      )}

                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => requestTransition(job, 'duplicate')}
                        className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                      >
                        <Copy className="h-3.5 w-3.5" />
                        Duplicate
                      </button>

                      {(job.status === 'DRAFT' || job.status === 'CHANGES_REQUESTED') && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => requestTransition(job, 'submit-approval')}
                          className="inline-flex items-center gap-1 rounded-xl border border-indigo-200 bg-indigo-50 px-2.5 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100 disabled:opacity-50"
                        >
                          <Send className="h-3.5 w-3.5" />
                          {job.status === 'CHANGES_REQUESTED' ? 'Resubmit Approval' : 'Submit Approval'}
                        </button>
                      )}

                      {(job.status === 'DRAFT' ||
                        job.status === 'CLOSED' ||
                        job.status === 'FILLED' ||
                        ((job.status === 'PENDING_APPROVAL' || job.status === 'CHANGES_REQUESTED') &&
                          canApprovePublish)) && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => requestTransition(job, 'publish')}
                          className="inline-flex items-center gap-1 rounded-xl border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 disabled:opacity-50"
                        >
                          <Globe className="h-3.5 w-3.5" />
                          Publish
                        </button>
                      )}

                      {job.status === 'OPEN' && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => requestTransition(job, 'pause')}
                          className="inline-flex items-center gap-1 rounded-xl border border-orange-200 bg-orange-50 px-2.5 py-1.5 text-xs font-semibold text-orange-700 hover:bg-orange-100 disabled:opacity-50"
                        >
                          <PauseCircle className="h-3.5 w-3.5" />
                          Pause
                        </button>
                      )}

                      {job.status === 'PAUSED' && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => requestTransition(job, 'reopen')}
                          className="inline-flex items-center gap-1 rounded-xl border border-emerald-200 bg-emerald-50 px-2.5 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 disabled:opacity-50"
                        >
                          <PlayCircle className="h-3.5 w-3.5" />
                          Resume
                        </button>
                      )}

                      {(job.status === 'OPEN' || job.status === 'PAUSED') && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => requestTransition(job, 'fill')}
                          className="inline-flex items-center gap-1 rounded-xl border border-teal-200 bg-teal-50 px-2.5 py-1.5 text-xs font-semibold text-teal-700 hover:bg-teal-100 disabled:opacity-50"
                        >
                          <UserCheck className="h-3.5 w-3.5" />
                          Mark Filled
                        </button>
                      )}

                      {job.status !== 'CLOSED' && job.status !== 'ARCHIVED' && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => requestTransition(job, 'close')}
                          className="inline-flex items-center gap-1 rounded-xl border border-amber-200 bg-amber-50 px-2.5 py-1.5 text-xs font-semibold text-amber-800 hover:bg-amber-100 disabled:opacity-50"
                        >
                          <Lock className="h-3.5 w-3.5" />
                          Close
                        </button>
                      )}

                      {job.status !== 'ARCHIVED' && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => requestTransition(job, 'archive')}
                          className="inline-flex items-center gap-1 rounded-xl border border-rose-200 px-2.5 py-1.5 text-xs font-semibold text-rose-600 hover:bg-rose-50 disabled:opacity-50"
                        >
                          <Archive className="h-3.5 w-3.5" />
                          Archive
                        </button>
                      )}
                    </div>
                  </div>
                </article>
              );
            })
          )}
        </div>
      </main>

      {/* Guided 3-Section Create / Edit Job Modal */}
      <RecruiterJobFormModal
        open={modalOpen}
        editingJob={editingJob}
        companyName={teamOptions.companyName}
        canPickOwnerRecruiter={canPickOwnerRecruiter}
        teamOptions={teamOptions}
        saving={saving}
        serverError={formError}
        serverFieldErrors={formFieldErrors}
        onClose={() => setModalOpen(false)}
        onSave={handleSaveJob}
      />

      {/* Candidate-Facing Preview Modal */}
      {(loadingPreview || previewJob) && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/55 p-4"
          role="dialog"
          aria-modal="true"
          aria-label="Candidate job preview"
        >
          <div className="max-h-[90vh] w-full max-w-4xl overflow-y-auto rounded-2xl bg-slate-50 p-6 shadow-2xl">
            <div className="mb-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-3">
              <div className="flex items-center gap-2 text-xs font-semibold text-indigo-900">
                <Eye className="h-4 w-4 text-indigo-600" />
                <span>Candidate-Facing Preview</span>
              </div>
              <div className="flex items-center gap-2">
                {previewJob && previewJob.status !== 'ARCHIVED' && (
                  <button
                    type="button"
                    onClick={() => {
                      const target = previewJob;
                      setPreviewJob(null);
                      openEditModal(target);
                    }}
                    className="rounded-xl border border-indigo-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Edit Opening
                  </button>
                )}
                {previewJob &&
                  (previewJob.status === 'DRAFT' ||
                    ((previewJob.status === 'PENDING_APPROVAL' || previewJob.status === 'CHANGES_REQUESTED') &&
                      canApprovePublish)) && (
                    <button
                      type="button"
                      onClick={() => executeTransition(previewJob, 'publish')}
                      className="rounded-xl bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                    >
                      Publish Opening
                    </button>
                  )}
                <button
                  type="button"
                  onClick={() => setPreviewJob(null)}
                  className="rounded-lg p-1 text-slate-500 hover:bg-white"
                  aria-label="Close preview"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>

            {loadingPreview ? (
              <div className="flex items-center gap-2 rounded-2xl bg-white p-10 text-sm text-slate-500">
                <Loader2 className="h-5 w-5 animate-spin text-indigo-600" />
                <span>Rendering candidate preview...</span>
              </div>
            ) : (
              <CompanyJobPreviewContent job={previewJob} showStatusBadge showInternalDetails={false} />
            )}
          </div>
        </div>
      )}

      {/* Confirmation Modal for Closing / Archiving */}
      {confirmState && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="confirm-job-action-title"
        >
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
            <h2 id="confirm-job-action-title" className="text-lg font-bold text-slate-900">
              {confirmState.action === 'archive'
                ? 'Archive Job Opening?'
                : 'Close Job Opening?'}
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              {confirmState.action === 'archive'
                ? `Archiving "${confirmState.job.title}" permanently locks edits and removes it from candidate discovery.`
                : `Closing "${confirmState.job.title}" stops new candidate applications. You can still reopen or duplicate it later.`}
            </p>
            <div className="mt-6 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmState(null)}
                className="rounded-xl border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={busyJobId === confirmState.job.id}
                onClick={() => executeTransition(confirmState.job, confirmState.action)}
                className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-60 ${
                  confirmState.action === 'archive'
                    ? 'bg-rose-600 hover:bg-rose-700'
                    : 'bg-amber-600 hover:bg-amber-700'
                }`}
              >
                {busyJobId === confirmState.job.id && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                {confirmState.action === 'archive' ? 'Confirm Archive' : 'Confirm Close'}
              </button>
            </div>
          </div>
        </div>
      )}

      <Footer />
    </div>
  );
}
