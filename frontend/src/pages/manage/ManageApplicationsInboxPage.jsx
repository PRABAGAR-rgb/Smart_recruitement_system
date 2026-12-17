import {
  AlertCircle,
  Briefcase,
  CalendarPlus,
  CheckCircle2,
  Clock,
  Download,
  ExternalLink,
  Eye,
  FileText,
  Loader2,
  Lock,
  MessageSquarePlus,
  Search,
  Send,
  Users,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import ResumePreviewModal from '../../components/candidate/ResumePreviewModal';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import {
  formatCandidateStageLabel,
  formatDate,
  formatDateTime,
  formatFileSize,
  getStageBadge,
} from '../../utils/formatters';

function getEmailStatusDisplay(status) {
  switch ((status || '').toUpperCase()) {
    case 'DELIVERED':
      return { label: 'Delivered', cls: 'border-emerald-200 bg-emerald-50 text-emerald-800' };
    case 'ACCEPTED_BY_PROVIDER':
      return { label: 'Accepted by mail provider', cls: 'border-indigo-200 bg-indigo-50 text-indigo-800' };
    case 'DEFERRED':
      return { label: 'Deferred', cls: 'border-amber-200 bg-amber-50 text-amber-800' };
    case 'BOUNCED':
      return { label: 'Bounced', cls: 'border-rose-200 bg-rose-50 text-rose-800' };
    case 'FAILED':
      return { label: 'Failed', cls: 'border-rose-200 bg-rose-50 text-rose-800' };
    case 'DRY_RUN':
      return { label: 'Dry-run (not sent)', cls: 'border-slate-200 bg-slate-100 text-slate-700' };
    case 'SKIPPED_NO_EMAIL':
      return { label: 'No verified email', cls: 'border-amber-200 bg-amber-50 text-amber-800' };
    case 'NOT_REQUESTED':
      return { label: 'Not requested', cls: 'border-slate-200 bg-slate-100 text-slate-600' };
    default:
      return { label: status || 'Unknown', cls: 'border-slate-200 bg-slate-100 text-slate-700' };
  }
}

export default function ManageApplicationsInboxPage() {
  const { user } = useAuth();
  const isCompanyAdmin = user?.role === 'COMPANY_ADMIN';

  const [jobs, setJobs] = useState([]);
  const [stages, setStages] = useState([]);
  const [applications, setApplications] = useState([]);

  const [jobFilter, setJobFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [sortBy, setSortBy] = useState('applied_desc');
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState(null);

  const [targetStage, setTargetStage] = useState('');
  const [transitionNote, setTransitionNote] = useState('');
  const [notifyCandidate, setNotifyCandidate] = useState(true);
  const [newNote, setNewNote] = useState('');

  const [loading, setLoading] = useState(true);
  const [updatingStage, setUpdatingStage] = useState(false);
  const [retryingEmail, setRetryingEmail] = useState(false);
  const [addingNote, setAddingNote] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [emailAcceptedInfo, setEmailAcceptedInfo] = useState(null);
  const [emailWarning, setEmailWarning] = useState(null);
  const [previewTarget, setPreviewTarget] = useState(null);

  const loadInbox = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [jobsRes, stagesRes, appsRes] = await Promise.all([
        recruitmentApi.listManagedJobs(),
        recruitmentApi.getPipelineStages(),
        recruitmentApi.listManagedApplications({
          jobId: jobFilter || undefined,
          status: statusFilter || undefined,
          q: search.trim() || undefined,
          sortBy,
        }),
      ]);
      const nextJobs = jobsRes?.data || [];
      const nextStages = stagesRes?.data || [];
      const nextApps = appsRes?.data || [];
      setJobs(nextJobs);
      setStages(nextStages);
      setApplications(nextApps);
      setSelectedId((prev) => {
        if (prev && nextApps.some((a) => a.id === prev)) return prev;
        return isCompanyAdmin ? null : nextApps[0]?.id || null;
      });
    } catch (err) {
      setError(extractApiError(err, 'Unable to load recruiter applications inbox.').message);
    } finally {
      setLoading(false);
    }
  }, [isCompanyAdmin, jobFilter, statusFilter, search, sortBy]);

  useEffect(() => {
    loadInbox();
  }, [loadInbox]);

  const selected = applications.find((a) => a.id === selectedId) || null;

  useEffect(() => {
    if (!isCompanyAdmin || !selected) return undefined;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && !previewTarget) {
        setSelectedId(null);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.body.style.overflow = prevOverflow;
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isCompanyAdmin, selected, previewTarget]);

  useEffect(() => {
    if (selected) {
      const nextStage = stages.find((s) => s !== selected.status) || stages[0] || '';
      setTargetStage(nextStage);
    }
  }, [selected, stages]);

  const filterStageOptions = Array.from(new Set([...stages, 'WITHDRAWN']));

  const applyStageNotificationFeedback = (applicationId, updated) => {
    const emailStatus = updated?.emailNotificationStatus;
    const emailMessage = updated?.emailNotificationMessage;
    const diagnostics = updated?.emailDiagnostics || null;
    if (emailStatus === 'DELIVERED') {
      setEmailAcceptedInfo(null);
      setEmailWarning(null);
      setNotice(
        emailMessage ||
          `Status updated to ${formatCandidateStageLabel(updated?.status)}. Candidate notified in-app and email confirmed delivered.`
      );
    } else if (emailStatus === 'ACCEPTED_BY_PROVIDER') {
      setNotice('');
      setEmailWarning(null);
      setEmailAcceptedInfo({
        applicationId,
        message: emailMessage,
        diagnostics,
      });
    } else if (emailStatus === 'NOT_REQUESTED') {
      setEmailAcceptedInfo(null);
      setEmailWarning(null);
      setNotice(
        emailMessage ||
          `Status updated to ${formatCandidateStageLabel(updated?.status)} without candidate notifications.`
      );
    } else {
      setNotice('');
      setEmailAcceptedInfo(null);
      setEmailWarning({
        applicationId,
        canRetry:
          emailStatus === 'FAILED' || emailStatus === 'BOUNCED' || emailStatus === 'DEFERRED',
        message:
          emailMessage ||
          'Application status saved and in-app notification sent, but candidate email was not delivered.',
        diagnostics,
      });
    }
  };

  const handleStageUpdate = async (e) => {
    e.preventDefault();
    if (!selected || !targetStage) return;
    setError('');
    setNotice('');
    setEmailAcceptedInfo(null);
    setEmailWarning(null);
    setUpdatingStage(true);
    try {
      const res = await recruitmentApi.updateApplicationStage(selected.id, {
        stage: targetStage,
        internalNote: transitionNote.trim() || null,
        notifyCandidate,
      });
      const updated = res?.data;
      if (updated) {
        setApplications((prev) => prev.map((a) => (a.id === updated.id ? updated : a)));
      }
      setTransitionNote('');
      applyStageNotificationFeedback(selected.id, updated);
    } catch (err) {
      setError(extractApiError(err, 'Unable to update application status.').message);
    } finally {
      setUpdatingStage(false);
    }
  };

  const handleRetryStatusEmail = async (overrideApplicationId) => {
    const targetAppId =
      typeof overrideApplicationId === 'number'
        ? overrideApplicationId
        : emailWarning?.applicationId;
    if (!targetAppId) return;
    setError('');
    setNotice('');
    setEmailAcceptedInfo(null);
    setRetryingEmail(true);
    try {
      const res = await recruitmentApi.retryApplicationStatusEmail(targetAppId);
      const updated = res?.data;
      if (updated) {
        setApplications((prev) => prev.map((a) => (a.id === updated.id ? updated : a)));
      }
      applyStageNotificationFeedback(targetAppId, updated);
    } catch (err) {
      setError(extractApiError(err, 'Unable to retry candidate email notification.').message);
    } finally {
      setRetryingEmail(false);
    }
  };

  const handleAddNote = async (e) => {
    e.preventDefault();
    if (!selected || !newNote.trim()) return;
    setError('');
    setNotice('');
    setAddingNote(true);
    try {
      const res = await recruitmentApi.addInternalNote(selected.id, newNote.trim());
      const updated = res?.data;
      if (updated) {
        setApplications((prev) => prev.map((a) => (a.id === updated.id ? updated : a)));
      }
      setNewNote('');
      setNotice('Private internal note added.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to save internal note.').message);
    } finally {
      setAddingNote(false);
    }
  };

  const handleDownloadResume = async (resume) => {
    try {
      await recruitmentApi.downloadResume(resume.id, resume.fileName);
    } catch (err) {
      setError(extractApiError(err, 'Unable to download candidate resume.').message);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              Applications Inbox
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Review applications routed to your authorized job openings, inspect resumes and
              candidate profiles, and update hiring statuses.
            </p>
          </div>
          <Link
            to="/manage/jobs"
            className="inline-flex items-center gap-2 self-start rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Briefcase className="h-4 w-4" />
            Manage Job Openings
          </Link>
        </div>

        {/* Filters */}
        <div className="mt-6 grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm md:grid-cols-12">
          <div className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 md:col-span-4">
            <Search className="h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search candidate name, email, or job title..."
              className="w-full bg-transparent text-sm focus:outline-none"
            />
          </div>

          <select
            value={jobFilter}
            onChange={(e) => setJobFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm md:col-span-3"
          >
            <option value="">All Authorized Jobs</option>
            {jobs.map((j) => (
              <option key={j.id} value={j.id}>
                {j.title}
              </option>
            ))}
          </select>

          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm md:col-span-3"
          >
            <option value="">All Statuses</option>
            {filterStageOptions.map((stage) => (
              <option key={stage} value={stage}>
                {formatCandidateStageLabel(stage)}
              </option>
            ))}
          </select>

          <select
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm md:col-span-2"
          >
            <option value="applied_desc">Newest First</option>
            <option value="match_desc">Highest Match</option>
            <option value="experience_desc">Most Experienced</option>
          </select>
        </div>

        {error && (
          <div className="mt-4 flex items-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {notice && (
          <div className="mt-4 flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{notice}</span>
          </div>
        )}

        {emailAcceptedInfo && (
          <div className="mt-4 space-y-1 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-3 text-sm text-indigo-900">
            <div className="flex items-center gap-2 font-medium">
              <Send className="h-4 w-4 shrink-0 text-indigo-600" />
              <span>
                {emailAcceptedInfo.message ||
                  'Accepted by mail provider. Final inbox delivery can take time and depends on the recipient’s mail system.'}
              </span>
            </div>
            {emailAcceptedInfo.diagnostics && (
              <p className="pl-6 text-xs text-indigo-700">
                State: <strong>Accepted by mail provider</strong>
                {emailAcceptedInfo.diagnostics.recipient && ` • Recipient: ${emailAcceptedInfo.diagnostics.recipient}`}
                {emailAcceptedInfo.diagnostics.providerHost && ` • Host: ${emailAcceptedInfo.diagnostics.providerHost}`}
                {emailAcceptedInfo.diagnostics.smtpResponse && ` • SMTP: ${emailAcceptedInfo.diagnostics.smtpResponse}`}
                {emailAcceptedInfo.diagnostics.messageId && ` • Message-ID: ${emailAcceptedInfo.diagnostics.messageId}`}
              </p>
            )}
          </div>
        )}

        {emailWarning && (
          <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <AlertCircle className="h-4 w-4 shrink-0 text-amber-600" />
                <span>{emailWarning.message}</span>
              </div>
              {emailWarning.diagnostics && (
                <p className="pl-6 text-xs text-amber-800">
                  {emailWarning.diagnostics.diagnosticCode && `Diagnostic: ${emailWarning.diagnostics.diagnosticCode}`}
                  {emailWarning.diagnostics.recipient && ` • Recipient: ${emailWarning.diagnostics.recipient}`}
                  {emailWarning.diagnostics.providerHost && ` • Host: ${emailWarning.diagnostics.providerHost}`}
                  {emailWarning.diagnostics.smtpResponse && ` • Provider: ${emailWarning.diagnostics.smtpResponse}`}
                </p>
              )}
            </div>
            {emailWarning.canRetry && (
              <button
                type="button"
                onClick={handleRetryStatusEmail}
                disabled={retryingEmail}
                className="inline-flex items-center gap-1.5 rounded-lg border border-amber-300 bg-white px-3 py-1.5 text-xs font-semibold text-amber-900 hover:bg-amber-100 disabled:opacity-50"
              >
                {retryingEmail && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                Retry Email
              </button>
            )}
          </div>
        )}

        <div className={isCompanyAdmin ? 'mt-6' : 'mt-6 grid gap-6 lg:grid-cols-12'}>
          {/* Application List */}
          <div className={isCompanyAdmin ? 'space-y-3' : 'space-y-3 lg:col-span-5'}>
            {loading ? (
              <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-14 text-sm text-slate-500">
                <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
                Loading applications...
              </div>
            ) : applications.length === 0 ? (
              <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center">
                <Users className="mx-auto h-10 w-10 text-slate-300" />
                <h2 className="mt-3 text-base font-semibold text-slate-900">
                  No applications found
                </h2>
                <p className="mt-1 text-xs text-slate-500">
                  Applications submitted to your assigned jobs will appear here automatically.
                </p>
              </div>
            ) : (
              applications.map((app) => {
                const isSelected = app.id === selectedId;
                return (
                  <button
                    key={app.id}
                    type="button"
                    onClick={() => setSelectedId(app.id)}
                    className={`w-full rounded-2xl border p-4 text-left transition ${
                      isSelected
                        ? 'border-indigo-400 bg-indigo-50/40 ring-2 ring-indigo-100'
                        : 'border-slate-200 bg-white hover:border-indigo-200'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <p className="truncate font-semibold text-slate-900">
                          {app.candidate?.fullName}
                        </p>
                        <p className="truncate text-xs font-medium text-indigo-700">
                          {app.jobTitle}
                        </p>
                      </div>
                      <span
                        className={`shrink-0 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${getStageBadge(
                          app.status
                        )}`}
                      >
                        {formatCandidateStageLabel(app.status)}
                      </span>
                    </div>

                    <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
                      <span>Applied {formatDate(app.appliedAt)}</span>
                      <span className="inline-flex items-center gap-1">
                        <FileText className="h-3.5 w-3.5 text-slate-400" />
                        {app.resume?.fileName || 'No file'}
                      </span>
                    </div>
                  </button>
                );
              })
            )}
          </div>

          {/* Detail Panel (side-by-side for Recruiter/Super Admin; centered modal on click for Company Admin) */}
          {(!isCompanyAdmin || selected) && (
            <div
              className={
                isCompanyAdmin
                  ? 'fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-sm'
                  : 'lg:col-span-7'
              }
              role={isCompanyAdmin ? 'dialog' : undefined}
              aria-modal={isCompanyAdmin ? 'true' : undefined}
              aria-labelledby={isCompanyAdmin ? 'company-app-detail-title' : undefined}
              onClick={
                isCompanyAdmin
                  ? (e) => {
                      if (e.target === e.currentTarget) setSelectedId(null);
                    }
                  : undefined
              }
            >
              {!selected ? (
                <div className="rounded-2xl border border-slate-200 bg-white p-12 text-center text-sm text-slate-500">
                  Select an application from the inbox to review candidate details, preview resume,
                  and update status.
                </div>
              ) : (
                <div
                  className={
                    isCompanyAdmin
                      ? 'flex max-h-[85vh] w-full max-w-3xl flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl'
                      : 'space-y-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm'
                  }
                >
                  {isCompanyAdmin && (
                    <div className="flex items-center justify-between border-b border-slate-200 bg-slate-50 px-6 py-3.5">
                      <span
                        id="company-app-detail-title"
                        className="text-sm font-bold text-slate-900"
                      >
                        Application Details
                      </span>
                      <button
                        type="button"
                        onClick={() => setSelectedId(null)}
                        aria-label="Close application details"
                        className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                      >
                        <X className="h-3.5 w-3.5" />
                        Back to List
                      </button>
                    </div>
                  )}
                  <div className={isCompanyAdmin ? 'space-y-6 overflow-y-auto p-6' : 'space-y-6'}>
                <div className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-100 pb-4">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="text-xl font-bold text-slate-900">
                        {selected.candidate?.fullName}
                      </h2>
                      <span
                        className={`rounded-full border px-3 py-0.5 text-xs font-semibold ${getStageBadge(
                          selected.status
                        )}`}
                      >
                        {formatCandidateStageLabel(selected.status)}
                      </span>
                    </div>
                    <p className="mt-1 text-sm font-medium text-indigo-700">
                      {selected.jobTitle}
                    </p>
                    <p className="mt-0.5 text-xs text-slate-500">
                      {selected.candidate?.email}
                      {selected.candidate?.phone ? ` • ${selected.candidate.phone}` : ''}
                      {selected.candidate?.location ? ` • ${selected.candidate.location}` : ''}
                    </p>
                    <p className="mt-1 text-xs text-slate-400">
                      Submitted {formatDateTime(selected.appliedAt)}
                    </p>
                  </div>

                  <div className="flex flex-wrap gap-2">
                    {!isCompanyAdmin && (
                      <Link
                        to={`/manage/jobs/${selected.jobId}/applications`}
                        className="inline-flex items-center gap-1 rounded-xl border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                      >
                        <CalendarPlus className="h-3.5 w-3.5" />
                        Schedule Interview
                      </Link>
                    )}
                    <Link
                      to={`/manage/jobs/${selected.jobId}/applications`}
                      className="inline-flex items-center gap-1 rounded-xl border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <ExternalLink className="h-3.5 w-3.5" />
                      Full Job Pipeline
                    </Link>
                  </div>
                </div>

                {/* Resume Actions */}
                <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Submitted Resume
                  </p>
                  {selected.resume ? (
                    <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-slate-900">
                          {selected.resume.fileName}
                        </p>
                        <p className="text-xs text-slate-500">
                          {formatFileSize(selected.resume.fileSize)}
                        </p>
                      </div>
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            setPreviewTarget({
                              id: selected.resume.id,
                              fileName: selected.resume.fileName,
                            })
                          }
                          className="inline-flex items-center gap-1 rounded-xl border border-indigo-200 bg-white px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          View PDF
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDownloadResume(selected.resume)}
                          className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                        >
                          <Download className="h-3.5 w-3.5" />
                          Download
                        </button>
                      </div>
                    </div>
                  ) : (
                    <p className="mt-1 text-xs text-slate-500">No resume file attached.</p>
                  )}
                </div>

                {/* Candidate Profile Summary */}
                <div className="space-y-2 text-xs text-slate-600">
                  <p className="font-semibold uppercase tracking-wide text-slate-500">
                    Candidate Profile
                  </p>
                  {selected.candidate?.headline && (
                    <p className="text-sm font-medium text-slate-800">
                      {selected.candidate.headline}
                    </p>
                  )}
                  <div className="grid gap-2 sm:grid-cols-2">
                    <div>
                      <span className="font-semibold text-slate-700">Experience: </span>
                      {selected.candidate?.yearsOfExperience ?? 0} years
                    </div>
                    <div>
                      <span className="font-semibold text-slate-700">Education: </span>
                      {selected.candidate?.education || '—'}
                    </div>
                  </div>
                  {selected.candidate?.skills?.length > 0 && (
                    <div className="flex flex-wrap gap-1.5 pt-1">
                      {selected.candidate.skills.map((sk) => (
                        <span
                          key={sk}
                          className="rounded-lg bg-indigo-50 px-2.5 py-0.5 text-[11px] font-semibold text-indigo-700"
                        >
                          {sk}
                        </span>
                      ))}
                    </div>
                  )}
                  <div className="flex flex-wrap gap-4 pt-1">
                    {selected.candidate?.linkedinUrl && (
                      <a
                        href={selected.candidate.linkedinUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="font-semibold text-indigo-600 hover:underline"
                      >
                        LinkedIn Profile &rarr;
                      </a>
                    )}
                    {selected.candidate?.portfolioUrl && (
                      <a
                        href={selected.candidate.portfolioUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="font-semibold text-indigo-600 hover:underline"
                      >
                        Portfolio / GitHub &rarr;
                      </a>
                    )}
                  </div>
                </div>

                {/* Update Status */}
                {!isCompanyAdmin && (
                  <form
                    onSubmit={handleStageUpdate}
                    className="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4"
                  >
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-700">
                      Update Application Status
                    </p>
                    <div className="grid gap-3 sm:grid-cols-2">
                      <select
                        value={targetStage}
                        onChange={(e) => setTargetStage(e.target.value)}
                        className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                      >
                        {stages.map((st) => (
                          <option key={st} value={st} disabled={st === selected.status}>
                            {formatCandidateStageLabel(st)}
                            {st === selected.status ? ' (Current)' : ''}
                          </option>
                        ))}
                      </select>
                      <button
                        type="submit"
                        disabled={updatingStage || !targetStage || targetStage === selected.status}
                        className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
                      >
                        {updatingStage ? (
                          <Loader2 className="h-3.5 w-3.5 animate-spin" />
                        ) : (
                          <Send className="h-3.5 w-3.5" />
                        )}
                        {notifyCandidate ? 'Update Status & Notify Candidate' : 'Update Status Only'}
                      </button>
                    </div>
                    <label className="flex items-center gap-2 text-xs font-medium text-slate-700">
                      <input
                        type="checkbox"
                        checked={notifyCandidate}
                        onChange={(e) => setNotifyCandidate(e.target.checked)}
                        className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                      />
                      Notify Candidate (send in-app notification and email)
                    </label>
                    <input
                      type="text"
                      value={transitionNote}
                      onChange={(e) => setTransitionNote(e.target.value)}
                      placeholder="Optional private internal note (never shown to candidate)..."
                      className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                    />
                  </form>
                )}

                {/* Persisted Candidate Email Delivery Status */}
                {(selected.emailNotificationStatus || selected.emailDiagnostics) && (
                  <div className="space-y-2 rounded-xl border border-slate-200 bg-slate-50/70 p-4">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <p className="text-xs font-semibold uppercase tracking-wide text-slate-700">
                        Candidate Email Delivery Status
                      </p>
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${
                          getEmailStatusDisplay(
                            selected.emailDiagnostics?.state || selected.emailNotificationStatus
                          ).cls
                        }`}
                      >
                        {
                          getEmailStatusDisplay(
                            selected.emailDiagnostics?.state || selected.emailNotificationStatus
                          ).label
                        }
                      </span>
                    </div>
                    <p className="text-xs text-slate-700">
                      <span className="font-semibold">Recipient: </span>
                      {selected.emailDiagnostics?.recipient || selected.candidate?.email || '—'}
                    </p>
                    {selected.emailNotificationMessage && (
                      <p className="text-xs text-slate-600">{selected.emailNotificationMessage}</p>
                    )}
                    {selected.emailDiagnostics && (
                      <p className="text-[11px] text-slate-500">
                        {selected.emailDiagnostics.providerHost &&
                          `Provider: ${selected.emailDiagnostics.providerHost}`}
                        {selected.emailDiagnostics.smtpResponse &&
                          ` • Response: ${selected.emailDiagnostics.smtpResponse}`}
                        {selected.emailDiagnostics.messageId &&
                          ` • Message-ID: ${selected.emailDiagnostics.messageId}`}
                        {selected.emailDiagnostics.lastEventAt &&
                          ` • Updated: ${formatDateTime(selected.emailDiagnostics.lastEventAt)}`}
                      </p>
                    )}
                    {!isCompanyAdmin &&
                      ['FAILED', 'BOUNCED', 'DEFERRED'].includes(
                        (selected.emailDiagnostics?.state || selected.emailNotificationStatus || '').toUpperCase()
                      ) && (
                        <button
                          type="button"
                          onClick={() => handleRetryStatusEmail(selected.id)}
                          disabled={retryingEmail}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-amber-300 bg-white px-3 py-1.5 text-xs font-semibold text-amber-900 hover:bg-amber-100 disabled:opacity-50"
                        >
                          {retryingEmail && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                          Retry Email
                        </button>
                      )}
                  </div>
                )}

                {/* Private Internal Notes */}
                <div className="space-y-3">
                  <div className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
                    <Lock className="h-3.5 w-3.5" />
                    Private Internal Notes (Hiring Team Only)
                  </div>
                  <form onSubmit={handleAddNote} className="flex gap-2">
                    <input
                      type="text"
                      value={newNote}
                      onChange={(e) => setNewNote(e.target.value)}
                      placeholder="Add a confidential evaluation note..."
                      className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-xs"
                    />
                    <button
                      type="submit"
                      disabled={addingNote || !newNote.trim()}
                      className="inline-flex items-center gap-1 rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
                    >
                      <MessageSquarePlus className="h-3.5 w-3.5" />
                      Add Note
                    </button>
                  </form>
                  {selected.internalNotes?.length > 0 && (
                    <ul className="space-y-2">
                      {selected.internalNotes.map((note) => (
                        <li
                          key={note.id}
                          className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs"
                        >
                          <p className="text-slate-800">{note.content}</p>
                          <p className="mt-1 text-[11px] text-slate-400">
                            {note.authorName} • {formatDateTime(note.createdAt)}
                          </p>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>

                {/* Status History */}
                {selected.statusHistory?.length > 0 && (
                  <div className="border-t border-slate-100 pt-4">
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Status History
                    </p>
                    <ol className="mt-2 space-y-1.5">
                      {selected.statusHistory.map((item) => (
                        <li key={item.id} className="flex items-center gap-2 text-xs text-slate-600">
                          <Clock className="h-3.5 w-3.5 text-indigo-500" />
                          <span className="font-semibold text-slate-800">
                            {item.fromStatus
                              ? `${formatCandidateStageLabel(item.fromStatus)} → ${formatCandidateStageLabel(
                                  item.toStatus
                                )}`
                              : formatCandidateStageLabel(item.toStatus)}
                          </span>
                          <span className="text-slate-400">
                            • {formatDateTime(item.changedAt)}
                          </span>
                        </li>
                      ))}
                    </ol>
                  </div>
                )}
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      </main>

      {previewTarget && (
        <ResumePreviewModal
          resumeId={previewTarget.id}
          fileName={previewTarget.fileName}
          onClose={() => setPreviewTarget(null)}
        />
      )}

      <Footer />
    </div>
  );
}
