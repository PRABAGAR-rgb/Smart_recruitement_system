import {
  AlertCircle,
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  Clock,
  Download,
  Eye,
  FileText,
  Loader2,
  MapPin,
  Search,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import ResumePreviewModal from '../../components/candidate/ResumePreviewModal';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import {
  formatCandidateStageLabel,
  formatDate,
  formatDateTime,
  formatEnumLabel,
  getStageBadge,
} from '../../utils/formatters';

export default function CandidateApplicationsPage() {
  const [applications, setApplications] = useState([]);
  const [stages, setStages] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [selectedApp, setSelectedApp] = useState(null);
  const [previewTarget, setPreviewTarget] = useState(null);

  const loadApplications = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [appsRes, stagesRes] = await Promise.all([
        recruitmentApi.listCandidateApplications(),
        recruitmentApi.getPipelineStages(),
      ]);
      setApplications(appsRes?.data || []);
      setStages(stagesRes?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load your applications.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadApplications();
  }, [loadApplications]);

  const filterStageOptions = Array.from(new Set([...stages, 'WITHDRAWN']));

  const filtered = applications.filter((app) => {
    const matchesStage = !statusFilter || app.status === statusFilter;
    const q = search.trim().toLowerCase();
    const matchesText =
      !q ||
      app.jobTitle?.toLowerCase().includes(q) ||
      app.companyName?.toLowerCase().includes(q) ||
      app.location?.toLowerCase().includes(q);
    return matchesStage && matchesText;
  });

  const handleDownload = async (resumeId, fileName) => {
    try {
      await recruitmentApi.downloadResume(resumeId, fileName);
    } catch (err) {
      setError(extractApiError(err, 'Unable to download resume.').message);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">My Applications</h1>
            <p className="mt-1 text-sm text-slate-600">
              Track your submitted applications, inspect submitted resumes, and follow status updates.
            </p>
          </div>
          <Link
            to="/jobs"
            className="inline-flex items-center gap-2 self-start rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700"
          >
            <Briefcase className="h-4 w-4" />
            Browse Open Jobs
          </Link>
        </div>

        <div className="mt-6 flex flex-col gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:flex-row">
          <div className="flex flex-1 items-center gap-2 rounded-xl border border-slate-200 px-3 py-2">
            <Search className="h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Filter by job title, company, or location..."
              className="w-full bg-transparent text-sm focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:outline-none"
          >
            <option value="">All Statuses</option>
            {filterStageOptions.map((stage) => (
              <option key={stage} value={stage}>
                {formatCandidateStageLabel(stage)}
              </option>
            ))}
          </select>
        </div>

        <div className="mt-6 space-y-4">
          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-14 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading your applications...
            </div>
          ) : error ? (
            <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
              <AlertCircle className="h-5 w-5 shrink-0" />
              <span>{error}</span>
            </div>
          ) : filtered.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
              <FileText className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">
                {applications.length === 0 ? 'No applications yet' : 'No matching applications'}
              </h2>
              <p className="mt-1 text-sm text-slate-600">
                {applications.length === 0
                  ? 'Explore published openings and apply with your PDF resume.'
                  : 'Try clearing your search or status filter.'}
              </p>
              {applications.length === 0 && (
                <Link
                  to="/jobs"
                  className="mt-5 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
                >
                  Find Jobs
                </Link>
              )}
            </div>
          ) : (
            filtered.map((app) => (
              <div
                key={app.id}
                className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
              >
                <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
                  <div>
                    <div className="flex flex-wrap items-center gap-2.5">
                      <Link
                        to={`/jobs/${app.jobId}`}
                        className="text-lg font-semibold text-slate-900 hover:text-indigo-600"
                      >
                        {app.jobTitle}
                      </Link>
                      <span
                        className={`rounded-full border px-3 py-0.5 text-xs font-semibold ${getStageBadge(
                          app.status
                        )}`}
                      >
                        {formatCandidateStageLabel(app.status)}
                      </span>
                    </div>
                    <div className="mt-1.5 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-slate-600">
                      <span className="inline-flex items-center gap-1">
                        <Building2 className="h-4 w-4 text-slate-400" />
                        {app.companyName}
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <MapPin className="h-4 w-4 text-slate-400" />
                        {app.location}
                      </span>
                      <span>{formatEnumLabel(app.employmentType)}</span>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2 sm:justify-end">
                    <button
                      type="button"
                      onClick={() => setSelectedApp(app)}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <Eye className="h-3.5 w-3.5" />
                      Application Details
                    </button>
                  </div>
                </div>

                <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3 text-xs text-slate-500">
                  <span>Submitted {formatDate(app.appliedAt)}</span>
                  {app.resumeId && (
                    <div className="flex items-center gap-3">
                      <button
                        type="button"
                        onClick={() =>
                          setPreviewTarget({
                            id: app.resumeId,
                            fileName: app.resumeFileName || 'resume.pdf',
                          })
                        }
                        className="inline-flex items-center gap-1 font-semibold text-indigo-600 hover:text-indigo-700"
                      >
                        <Eye className="h-3.5 w-3.5" />
                        Preview {app.resumeFileName || 'Resume'}
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDownload(app.resumeId, app.resumeFileName)}
                        className="inline-flex items-center gap-1 font-semibold text-slate-600 hover:text-slate-900"
                      >
                        <Download className="h-3.5 w-3.5" />
                        Download
                      </button>
                    </div>
                  )}
                </div>

                {app.statusHistory?.length > 0 && (
                  <div className="mt-3 border-t border-slate-100 pt-3">
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Status Updates
                    </p>
                    <ol className="mt-2 flex flex-wrap gap-2.5">
                      {app.statusHistory.map((item) => (
                        <li
                          key={item.id}
                          className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs"
                        >
                          <Clock className="h-3.5 w-3.5 text-indigo-500" />
                          <span className="font-semibold text-slate-800">
                            {item.fromStatus
                              ? `${formatCandidateStageLabel(item.fromStatus)} → ${formatCandidateStageLabel(
                                  item.toStatus
                                )}`
                              : formatCandidateStageLabel(item.toStatus)}
                          </span>
                          <span className="text-slate-400">{formatDateTime(item.changedAt)}</span>
                        </li>
                      ))}
                    </ol>
                  </div>
                )}
              </div>
            ))
          )}
        </div>
      </main>

      {/* Application Details Modal */}
      {selectedApp && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4 backdrop-blur-sm">
          <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl">
            <div className="flex items-start justify-between gap-4 border-b border-slate-200 pb-4">
              <div>
                <span
                  className={`inline-block rounded-full border px-3 py-0.5 text-xs font-semibold ${getStageBadge(
                    selectedApp.status
                  )}`}
                >
                  {formatCandidateStageLabel(selectedApp.status)}
                </span>
                <h2 className="mt-2 text-xl font-bold text-slate-900">{selectedApp.jobTitle}</h2>
                <p className="text-sm text-slate-600">
                  {selectedApp.companyName}
                  {selectedApp.department ? ` • ${selectedApp.department}` : ''}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setSelectedApp(null)}
                aria-label="Close details"
                className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="mt-5 grid gap-4 rounded-xl bg-slate-50 p-4 text-xs sm:grid-cols-2">
              <div>
                <p className="font-semibold uppercase tracking-wide text-slate-500">Location</p>
                <p className="mt-1 text-sm font-medium text-slate-900">{selectedApp.location}</p>
              </div>
              <div>
                <p className="font-semibold uppercase tracking-wide text-slate-500">
                  Job Type &amp; Work Mode
                </p>
                <p className="mt-1 text-sm font-medium text-slate-900">
                  {formatEnumLabel(selectedApp.employmentType)} •{' '}
                  {formatEnumLabel(selectedApp.workMode)}
                </p>
              </div>
              <div>
                <p className="font-semibold uppercase tracking-wide text-slate-500">
                  Submission Date
                </p>
                <p className="mt-1 text-sm font-medium text-slate-900">
                  {formatDateTime(selectedApp.appliedAt)}
                </p>
              </div>
              <div>
                <p className="font-semibold uppercase tracking-wide text-slate-500">
                  Job Closing Date
                </p>
                <p className="mt-1 inline-flex items-center gap-1 text-sm font-medium text-slate-900">
                  <Calendar className="h-3.5 w-3.5 text-slate-400" />
                  {selectedApp.applicationDeadline
                    ? formatDate(selectedApp.applicationDeadline)
                    : 'Open until filled'}
                </p>
              </div>
            </div>

            <div className="mt-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Submitted Resume
              </p>
              {selectedApp.resumeId ? (
                <div className="mt-2 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 p-3.5">
                  <div className="flex items-center gap-2.5">
                    <FileText className="h-5 w-5 text-indigo-600" />
                    <span className="text-sm font-semibold text-slate-900">
                      {selectedApp.resumeFileName || 'Submitted Resume.pdf'}
                    </span>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() =>
                        setPreviewTarget({
                          id: selectedApp.resumeId,
                          fileName: selectedApp.resumeFileName || 'resume.pdf',
                        })
                      }
                      className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                    >
                      <Eye className="h-3.5 w-3.5" />
                      Preview PDF
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        handleDownload(selectedApp.resumeId, selectedApp.resumeFileName)
                      }
                      className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      <Download className="h-3.5 w-3.5" />
                      Download
                    </button>
                  </div>
                </div>
              ) : (
                <p className="mt-2 text-sm text-slate-500">Resume file no longer attached.</p>
              )}
            </div>

            <div className="mt-5">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Status Timeline
              </p>
              {selectedApp.statusHistory?.length ? (
                <ol className="mt-2.5 space-y-2">
                  {selectedApp.statusHistory.map((item) => (
                    <li
                      key={item.id}
                      className="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-2 text-xs"
                    >
                      <span className="font-semibold text-slate-800">
                        {item.fromStatus
                          ? `${formatCandidateStageLabel(item.fromStatus)} → ${formatCandidateStageLabel(
                              item.toStatus
                            )}`
                          : formatCandidateStageLabel(item.toStatus)}
                      </span>
                      <span className="text-slate-500">{formatDateTime(item.changedAt)}</span>
                    </li>
                  ))}
                </ol>
              ) : (
                <p className="mt-2 text-sm text-slate-500">No status history recorded.</p>
              )}
            </div>

            <div className="mt-6 flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 pt-4">
              <Link
                to={`/jobs/${selectedApp.jobId}`}
                className="text-xs font-semibold text-indigo-600 hover:underline"
              >
                View Job Posting &rarr;
              </Link>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setSelectedApp(null)}
                  className="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800"
                >
                  Close
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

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
